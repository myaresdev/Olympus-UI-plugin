package com.myares.olympus.websocket;

import com.eu.habbo.core.ConfigurationManager;
import com.myares.olympus.settings.SettingDefaults;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.ssl.SslContext;
import io.netty.util.AttributeKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;

/**
 * Nitro websocket endpoint. Runs on the event loops of the emulator's GameServer, so it adds
 * no threads, but on its own bootstrap, so the TCP listener is never touched.
 * Config keys are the ones the old NitroWebsockets plugin used; existing rows keep working.
 */
public final class WebSocketServer {
    private static final Logger LOGGER = LoggerFactory.getLogger(WebSocketServer.class);

    /** Client address taken from the proxy header, when one is configured. */
    public static final AttributeKey<String> CLIENT_IP = AttributeKey.valueOf("olympus.ws.clientIp");

    static final String HOST_KEY = "ws.nitro.host";
    public static final String PORT_KEY = "ws.nitro.port";
    public static final String WHITELIST_KEY = HandshakeGuardHandler.WHITELIST_KEY;
    public static final String IP_HEADER_KEY = HandshakeGuardHandler.IP_HEADER_KEY;
    public static final String TLS_DIRECTORY_NAME = "ssl";
    private static final String DEFAULT_HOST = "0.0.0.0";
    private static final int DEFAULT_PORT = 2096;
    private static final File TLS_DIRECTORY = new File(TLS_DIRECTORY_NAME);

    private final HandshakeGuardHandler guard = new HandshakeGuardHandler();
    private Channel serverChannel;

    public boolean start(ConfigurationManager config, EventLoopGroup boss, EventLoopGroup workers) {
        registerDefaults(config);
        guard.reload(config);

        String host = config.getValue(HOST_KEY, DEFAULT_HOST);
        int port = config.getInt(PORT_KEY, DEFAULT_PORT);
        SslContext tls = TlsContextLoader.load(TLS_DIRECTORY);

        ServerBootstrap bootstrap = new ServerBootstrap()
                .group(boss, workers)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, 128)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                // Heap + unpooled like the stock GameServer: GameByteDecoder copies through
                // intermediate buffers it never releases, which would drain a pooled allocator.
                .childOption(ChannelOption.ALLOCATOR, new UnpooledByteBufAllocator(false))
                .childHandler(new WebSocketChannelInitializer(tls, guard));

        ChannelFuture bind = bootstrap.bind(host, port).awaitUninterruptibly();
        if (!bind.isSuccess()) {
            LOGGER.error("Olympus UI -> websocket could not bind {}:{}", host, port, bind.cause());
            return false;
        }

        serverChannel = bind.channel();
        LOGGER.info("Olympus UI -> websocket listening on {}://{}:{}", tls == null ? "ws" : "wss", host, port);
        return true;
    }

    public void reloadConfig(ConfigurationManager config) {
        guard.reload(config);
    }

    public void stop() {
        if (serverChannel == null) {
            return;
        }
        serverChannel.close().awaitUninterruptibly();
        serverChannel = null;
        LOGGER.info("Olympus UI -> websocket stopped.");
    }

    private static void registerDefaults(ConfigurationManager config) {
        SettingDefaults.register(config, HOST_KEY, DEFAULT_HOST);
        SettingDefaults.register(config, PORT_KEY, String.valueOf(DEFAULT_PORT));
        SettingDefaults.register(config, HandshakeGuardHandler.WHITELIST_KEY, HandshakeGuardHandler.DEFAULT_WHITELIST);
        SettingDefaults.register(config, HandshakeGuardHandler.IP_HEADER_KEY, "");
    }
}
