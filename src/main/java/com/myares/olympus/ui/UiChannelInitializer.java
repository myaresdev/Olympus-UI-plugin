package com.myares.olympus.ui;

import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.ssl.SslContext;
import io.netty.util.concurrent.EventExecutorGroup;

final class UiChannelInitializer extends ChannelInitializer<SocketChannel> {
    /** Setup payloads are two config files; anything bigger is not a request this server serves. */
    private static final int MAX_REQUEST_BYTES = 1024 * 1024;

    private final SslContext tls;
    private final EventExecutorGroup fileExecutors;
    private final UiHttpHandler handler;

    UiChannelInitializer(SslContext tls, EventExecutorGroup fileExecutors, UiHttpHandler handler) {
        this.tls = tls;
        this.fileExecutors = fileExecutors;
        this.handler = handler;
    }

    @Override
    protected void initChannel(SocketChannel channel) {
        ChannelPipeline pipeline = channel.pipeline();

        if (tls != null) {
            pipeline.addLast("tls", tls.newHandler(channel.alloc()));
        }
        pipeline.addLast("http", new HttpServerCodec());
        pipeline.addLast("httpAggregator", new HttpObjectAggregator(MAX_REQUEST_BYTES));
        // Disk reads happen off the game event loops: a slow asset fetch must not stall packets.
        pipeline.addLast(fileExecutors, "ui", handler);
    }
}
