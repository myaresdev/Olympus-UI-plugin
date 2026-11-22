package com.myares.olympus.habbicons;

import com.eu.habbo.messages.ServerMessage;
import io.netty.buffer.ByteBuf;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RoomUnitHabbiconComposerTest {
    @Test
    public void writesTheRoomUnitThenTheHabbicon() {
        ServerMessage message = new ServerMessage(RoomUnitHabbiconComposer.HEADER);
        RoomUnitHabbiconComposer.write(message, 7, 42);

        ByteBuf buf = message.get();
        try {
            assertEquals(buf.readableBytes() - 4, buf.readInt());
            assertEquals(9410, buf.readShort());
            assertEquals(7, buf.readInt());
            assertEquals(42, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void relaysOnlyPlausibleHabbiconIds() {
        assertTrue(UseHabbiconEvent.isHabbiconId(1));
        assertTrue(UseHabbiconEvent.isHabbiconId(UseHabbiconEvent.MAX_HABBICON_ID));
        assertFalse(UseHabbiconEvent.isHabbiconId(0));
        assertFalse(UseHabbiconEvent.isHabbiconId(-5));
        assertFalse(UseHabbiconEvent.isHabbiconId(UseHabbiconEvent.MAX_HABBICON_ID + 1));
    }
}
