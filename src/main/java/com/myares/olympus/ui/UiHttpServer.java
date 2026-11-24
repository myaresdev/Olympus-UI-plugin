package com.myares.olympus.ui;

import com.eu.habbo.Emulator;
import com.eu.habbo.core.ConfigurationManager;
import com.myares.olympus.custombadges.CustomBadges;
import com.myares.olympus.settings.SettingDefaults;
import com.myares.olympus.websocket.OriginWhitelist;
import com.myares.olympus.websocket.TlsContextLoader;
import com.myares.olympus.websocket.WebSocketServer;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.ssl.SslContext;
import io.netty.util.concurrent.DefaultEventExecutorGroup;
import io.netty.util.concurrent.DefaultThreadFactory;
import io.netty.util.concurrent.EventExecutorGroup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Setup API plus the two client config files, served next to the emulator: the client itself and the
 * game assets live on the hotel's web server and fetch their configuration from here. Optionally
 * ({@code olympus.ui.dir}, {@code olympus.ui.assets.dir}) this server can host them too.
 * Same event loops as the websocket, own bootstrap, own small thread pool for file reads.
 */
public final class UiHttpServer {
    private static final Logger LOGGER = LoggerFactory.getLogger(UiHttpServer.class);
    private static final int FILE_THREADS = 4;

    private Channel serverChannel;
    private EventExecutorGroup fileExecutors;
    private UiHttpHandler handler;
    private Runnable onWhitelistChanged = () -> { };

    /** Called after {@code websockets.whitelist} grew, so the running websocket picks the new host up. */
    public void onWhitelistChanged(Runnable callback) {
        this.onWhitelistChanged = callback;
    }

    public boolean start(ConfigurationManager config, EventLoopGroup boss, EventLoopGroup workers) {
        UiSettings settings = UiSettings.read(config);

        if (!settings.enabled) {
            LOGGER.info("Olympus UI -> http server disabled ({} = 0).", UiSettings.ENABLED_KEY);
            return false;
        }
        if (settings.servesClient() && !settings.uiDir.isDirectory()) {
            LOGGER.warn("Olympus UI -> {} = {} is not a folder, the client will not be served from here.", UiSettings.DIR_KEY, settings.uiDir.getAbsolutePath());
        }

        SslContext tls = TlsContextLoader.load(new File(WebSocketServer.TLS_DIRECTORY_NAME));
        SetupAuthorization authorization = new SetupAuthorization();
        SetupStore store = new SetupStore(settings.configurationDir);
        SetupApi api = new SetupApi(store, authorization, settings, tls != null, host -> allowOrigin(config, host), badgeSetting(config));
        handler = new UiHttpHandler(api, settings);
        fileExecutors = new DefaultEventExecutorGroup(FILE_THREADS, new DefaultThreadFactory("olympus-ui-http"));

        ServerBootstrap bootstrap = new ServerBootstrap()
                .group(boss, workers)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, 128)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childHandler(new UiChannelInitializer(tls, fileExecutors, handler));

        ChannelFuture bind = bootstrap.bind(settings.host, settings.port).awaitUninterruptibly();
        if (!bind.isSuccess()) {
            LOGGER.error("Olympus UI -> http server could not bind {}:{}", settings.host, settings.port, bind.cause());
            fileExecutors.shutdownGracefully();
            fileExecutors = null;
            return false;
        }

        serverChannel = bind.channel();
        String scheme = tls == null ? "http" : "https";
        String openUrl = scheme + "://" + browsableHost(settings.host) + ":" + settings.port + "/";
        LOGGER.info("Olympus UI -> setup api and client configuration on {} (bound to {}:{}), configuration in {}", openUrl, settings.host, settings.port, store.directory().getAbsolutePath());
        if (settings.servesClient()) {
            LOGGER.info("Olympus UI -> also serving the client from {}", settings.uiDir.getAbsolutePath());
        }
        if (store.isCompleted()) {
            LOGGER.info("Olympus UI -> configuration found, the client starts normally.");
        } else {
            LOGGER.info("Olympus UI -> setup pending: open the client from your CMS logged in with rank >= {}, or anywhere with setup token {}", settings.setupMinRank, authorization.token());
        }
        if (settings.servesAssets() && !settings.assetsPresent()) {
            LOGGER.warn("Olympus UI -> game assets not found in {} (expected bundled/ and gamedata/).", settings.assetsDir.getAbsolutePath());
        }
        return true;
    }

    public void reloadConfig(ConfigurationManager config) {
        if (handler != null) {
            handler.reload(UiSettings.read(config));
        }
    }

    public void stop() {
        if (serverChannel != null) {
            serverChannel.close().awaitUninterruptibly();
            serverChannel = null;
            LOGGER.info("Olympus UI -> http server stopped.");
        }
        if (fileExecutors != null) {
            fileExecutors.shutdownGracefully();
            fileExecutors = null;
        }
        handler = null;
    }

    private static AssetsFolder.BadgeSetting badgeSetting(ConfigurationManager config) {
        return new AssetsFolder.BadgeSetting() {
            @Override
            public String current() {
                return CustomBadges.directory();
            }

            @Override
            public void store(String directory) throws SQLException {
                SettingDefaults.store(config, CustomBadges.CONFIG_DIR, directory);
                LOGGER.info("Olympus UI -> {} = {}", CustomBadges.CONFIG_DIR, directory);
            }
        };
    }

    /* A wildcard bind is not an address a browser can open. */
    private static String browsableHost(String bindHost) {
        return bindHost.equals("0.0.0.0") || bindHost.equals("::") || bindHost.isEmpty() ? "localhost" : bindHost;
    }

    /* The UI is opened from this host, so its websocket handshake must pass the origin whitelist. */
    private void allowOrigin(ConfigurationManager config, String host) {
        String current = config.getValue(WebSocketServer.WHITELIST_KEY, "localhost");
        if (OriginWhitelist.parse(current).allows(OriginWhitelist.hostOf("http://" + host))) {
            return;
        }

        String updated = current.trim().isEmpty() ? host : current.trim() + "," + host;
        config.update(WebSocketServer.WHITELIST_KEY, updated);
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("UPDATE emulator_settings SET `value` = ? WHERE `key` = ? LIMIT 1")) {
            statement.setString(1, updated);
            statement.setString(2, WebSocketServer.WHITELIST_KEY);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not persist {} = {}", WebSocketServer.WHITELIST_KEY, updated, e);
        }
        LOGGER.info("Olympus UI -> {} now includes {}", WebSocketServer.WHITELIST_KEY, host);
        onWhitelistChanged.run();
    }
}
