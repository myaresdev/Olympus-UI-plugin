package com.myares.olympus.wordfilter;

import com.eu.habbo.messages.ServerMessage;
import io.netty.buffer.ByteBuf;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class ChatMaskingTest {
    private static ServerMessage chatPacket(String text) {
        ServerMessage message = new ServerMessage(1446);
        message.appendInt(7);
        message.appendString(text);
        message.appendInt(2);
        message.appendInt(5);
        message.appendInt(0);
        message.appendInt(text.length());
        return message;
    }

    @Test
    public void rewritesOnlyTheTextAndKeepsTheTrailingFields() {
        ServerMessage masked = ChatMasking.rewrite(chatPacket("ciao pippo"), Arrays.asList("pippo"));

        ByteBuf buffer = masked.get();
        assertEquals(buffer.readableBytes() - 4, buffer.readInt());
        assertEquals(1446, buffer.readShort());
        assertEquals(7, buffer.readInt());
        int length = buffer.readShort();
        byte[] raw = new byte[length];
        buffer.readBytes(raw);
        assertEquals("ciao bobba", new String(raw));
        assertEquals(2, buffer.readInt());
        assertEquals(5, buffer.readInt());
        assertEquals(0, buffer.readInt());
        assertEquals("ciao pippo".length(), buffer.readInt());
        assertEquals(0, buffer.readableBytes());
        buffer.release();
    }

    @Test
    public void leavesThePacketAloneWhenNothingMatches() {
        assertNull(ChatMasking.rewrite(chatPacket("ciao pluto"), Arrays.asList("pippo")));
    }
}
