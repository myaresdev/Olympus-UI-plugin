package com.myares.olympus.websocket;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.ContinuationWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketFrameAggregator;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class BinaryFrameDecoderTest {

    private static EmbeddedChannel pipeline() {
        return new EmbeddedChannel(new WebSocketFrameAggregator(1024), new BinaryFrameDecoder());
    }

    @Test
    public void aFragmentedMessageReachesTheGameDecodersInOnePiece() {
        EmbeddedChannel channel = pipeline();

        channel.writeInbound(new BinaryWebSocketFrame(false, 0, Unpooled.wrappedBuffer(new byte[] { 1, 2, 3 })));
        assertNull("nothing is forwarded until the last fragment", channel.readInbound());

        channel.writeInbound(new ContinuationWebSocketFrame(true, 0, Unpooled.wrappedBuffer(new byte[] { 4, 5 })));

        ByteBuf whole = channel.readInbound();
        byte[] bytes = new byte[whole.readableBytes()];
        whole.readBytes(bytes);
        whole.release();

        assertEquals(5, bytes.length);
        assertEquals(1, bytes[0]);
        assertEquals(5, bytes[4]);
        channel.finish();
    }

    @Test
    public void aWholeBinaryFramePassesAndTextIsDropped() {
        EmbeddedChannel channel = pipeline();

        channel.writeInbound(new TextWebSocketFrame("hello"));
        assertNull(channel.readInbound());

        channel.writeInbound(new BinaryWebSocketFrame(Unpooled.wrappedBuffer(new byte[] { 9 })));

        ByteBuf whole = channel.readInbound();
        assertEquals(1, whole.readableBytes());
        whole.release();
        channel.finish();
    }
}
