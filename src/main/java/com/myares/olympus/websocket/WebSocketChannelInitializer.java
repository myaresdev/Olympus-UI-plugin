package com.myares.olympus.websocket;

import com.eu.habbo.messages.PacketManager;
import com.eu.habbo.networking.gameserver.decoders.GameByteDecoder;
import com.eu.habbo.networking.gameserver.decoders.GameByteFrameDecoder;
import com.eu.habbo.networking.gameserver.decoders.GameClientMessageLogger;
import com.eu.habbo.networking.gameserver.decoders.GameMessageHandler;
import com.eu.habbo.networking.gameserver.decoders.GameMessageRateLimit;
import com.eu.habbo.networking.gameserver.encoders.GameServerMessageEncoder;
import com.eu.habbo.networking.gameserver.encoders.GameServerMessageLogger;
import com.eu.habbo.networking.gameserver.handlers.IdleTimeoutHandler;
import com.myares.olympus.permissions.UserPermissionsExtension;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolConfig;
import io.netty.handler.codec.http.websocketx.WebSocketFrameAggregator;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.ssl.SslContext;

/**
 * WebSocket envelope in front of the same decoder/encoder chain GameServer uses for TCP,
 * minus the Flash policy decoder (meaningless over HTTP) and the debug LoggingHandler.
 */
final class WebSocketChannelInitializer extends ChannelInitializer<SocketChannel> {
    /*
     * Mirrors of GameServer.initializePipeline / GameByteFrameDecoder. The emulator keeps these
     * private, so they are repeated here; if the stock values move, move these too.
     */
    private static final int STOCK_MAX_PACKET_LENGTH = 417792;
    private static final int STOCK_LENGTH_PREFIX_BYTES = 4;
    private static final int STOCK_PING_INTERVAL_SECONDS = 30;
    private static final int STOCK_PONG_TIMEOUT_SECONDS = 60;

    /** One game packet per message: anything larger is refused by GameByteFrameDecoder anyway. */
    private static final int MAX_FRAME_BYTES = STOCK_LENGTH_PREFIX_BYTES + STOCK_MAX_PACKET_LENGTH;
    /** Only the upgrade request is aggregated; anything bigger is not a handshake. */
    private static final int MAX_HANDSHAKE_BYTES = 16 * 1024;

    private final SslContext tls;
    private final HandshakeGuardHandler guard;
    private final BinaryFrameDecoder frameDecoder = new BinaryFrameDecoder();
    private final BinaryFrameEncoder frameEncoder = new BinaryFrameEncoder();
    private final GameMessageHandler gameMessageHandler = new GameMessageHandler();
    private final WebSocketServerProtocolConfig protocol = WebSocketServerProtocolConfig.newBuilder()
            .websocketPath("/")
            .checkStartsWith(true)
            .maxFramePayloadLength(MAX_FRAME_BYTES)
            .build();

    WebSocketChannelInitializer(SslContext tls, HandshakeGuardHandler guard) {
        this.tls = tls;
        this.guard = guard;
    }

    @Override
    protected void initChannel(SocketChannel channel) {
        ChannelPipeline pipeline = channel.pipeline();

        if (tls != null) {
            pipeline.addLast("tls", tls.newHandler(channel.alloc()));
        }
        pipeline.addLast("http", new HttpServerCodec());
        pipeline.addLast("httpAggregator", new HttpObjectAggregator(MAX_HANDSHAKE_BYTES));
        pipeline.addLast("handshakeGuard", guard);
        pipeline.addLast("websocket", new WebSocketServerProtocolHandler(protocol));
        // Chromium splits a message above ~128 KiB (a camera photo) into continuation frames.
        pipeline.addLast("frameAggregator", new WebSocketFrameAggregator(MAX_FRAME_BYTES));
        pipeline.addLast("frameDecoder", frameDecoder);
        pipeline.addLast("frameEncoder", frameEncoder);

        pipeline.addLast(new GameByteFrameDecoder());
        pipeline.addLast(new GameByteDecoder());
        if (PacketManager.DEBUG_SHOW_PACKETS) {
            pipeline.addLast(new GameClientMessageLogger());
        }
        pipeline.addLast("idleEventHandler", new IdleTimeoutHandler(STOCK_PING_INTERVAL_SECONDS, STOCK_PONG_TIMEOUT_SECONDS));
        pipeline.addLast(new GameMessageRateLimit());
        pipeline.addLast(gameMessageHandler);

        pipeline.addLast(new GameServerMessageEncoder());
        // Outbound handlers run tail to head: added after the encoder, this still sees ServerMessage.
        pipeline.addLast("permissionsExtension", new UserPermissionsExtension());
        if (PacketManager.DEBUG_SHOW_PACKETS) {
            pipeline.addLast(new GameServerMessageLogger());
        }
    }
}
