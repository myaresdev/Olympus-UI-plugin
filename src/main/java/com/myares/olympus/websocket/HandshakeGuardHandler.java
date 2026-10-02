package com.myares.olympus.websocket;

import com.eu.habbo.core.ConfigurationManager;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpHeaders;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.codec.http.HttpVersion;

/**
 * Sees only the HTTP upgrade request: rejects origins outside the whitelist and records the
 * real client address when a proxy header is configured. Stateless, so one instance serves
 * every connection and removes itself from the pipeline once the handshake goes through.
 */
@ChannelHandler.Sharable
final class HandshakeGuardHandler extends SimpleChannelInboundHandler<FullHttpRequest> {
    static final String WHITELIST_KEY = "websockets.whitelist";
    static final String IP_HEADER_KEY = "ws.nitro.ip.header";
    static final String DEFAULT_WHITELIST = "localhost";

    private volatile OriginWhitelist whitelist = OriginWhitelist.parse(DEFAULT_WHITELIST);
    private volatile String ipHeader = "";

    HandshakeGuardHandler() {
        super(FullHttpRequest.class, false);
    }

    void reload(ConfigurationManager config) {
        this.whitelist = OriginWhitelist.parse(config.getValue(WHITELIST_KEY, DEFAULT_WHITELIST));
        this.ipHeader = config.getValue(IP_HEADER_KEY, "").trim();
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest request) {
        HttpHeaders headers = request.headers();

        if (!whitelist.allows(OriginWhitelist.hostOf(headers.get(HttpHeaderNames.ORIGIN)))) {
            request.release();
            reject(ctx);
            return;
        }

        String header = ipHeader;
        if (!header.isEmpty()) {
            String forwarded = headers.get(header);
            if (forwarded != null && !forwarded.isEmpty()) {
                ctx.channel().attr(WebSocketServer.CLIENT_IP).set(firstAddress(forwarded));
            }
        }

        ctx.pipeline().remove(this);
        ctx.fireChannelRead(request);
    }

    private static void reject(ChannelHandlerContext ctx) {
        FullHttpResponse response = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, HttpResponseStatus.FORBIDDEN, Unpooled.EMPTY_BUFFER);
        HttpUtil.setContentLength(response, 0);
        ctx.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE);
    }

    /** X-Forwarded-For style headers carry a chain; the first entry is the client. */
    private static String firstAddress(String forwarded) {
        int comma = forwarded.indexOf(',');
        return (comma < 0 ? forwarded : forwarded.substring(0, comma)).trim();
    }
}
