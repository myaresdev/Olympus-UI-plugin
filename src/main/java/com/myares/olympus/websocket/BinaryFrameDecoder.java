package com.myares.olympus.websocket;

import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageDecoder;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketFrame;

import java.util.List;

/**
 * Hands the payload of binary frames to the stock game decoders as a plain ByteBuf (retained,
 * not copied). Fragmented messages are already whole here (WebSocketFrameAggregator sits
 * upstream); text frames are not part of the protocol and are dropped.
 */
@ChannelHandler.Sharable
final class BinaryFrameDecoder extends MessageToMessageDecoder<WebSocketFrame> {

    @Override
    protected void decode(ChannelHandlerContext ctx, WebSocketFrame frame, List<Object> out) {
        if (frame instanceof BinaryWebSocketFrame) {
            out.add(frame.content().retain());
        }
    }
}
