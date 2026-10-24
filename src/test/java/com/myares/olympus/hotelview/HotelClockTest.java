package com.myares.olympus.hotelview;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class HotelClockTest {
    private static byte[] packetWithTransmit(long ntpSeconds, long fraction) {
        byte[] packet = new byte[48];
        for (int i = 0; i < 4; i++) {
            packet[40 + i] = (byte) (ntpSeconds >>> (24 - 8 * i));
            packet[44 + i] = (byte) (fraction >>> (24 - 8 * i));
        }
        return packet;
    }

    @Test
    public void theTransmitTimestampIsConvertedFrom1900ToUnixMillis() {
        // 2026-10-24T08:00:00Z = 1 792 828 800 Unix seconds = 4 001 817 600 NTP seconds (past the 2^31 sign bit).
        assertEquals(1792828800_000L, HotelClock.transmitTimestampMillis(packetWithTransmit(4001817600L, 0)));
    }

    @Test
    public void theFractionAddsMillis() {
        assertEquals(1792828800_500L, HotelClock.transmitTimestampMillis(packetWithTransmit(4001817600L, 0x80000000L)));
    }

    @Test
    public void anEmptyTimestampIsRejected() {
        try {
            HotelClock.transmitTimestampMillis(new byte[48]);
            fail("a zeroed packet must not be taken as 1900-01-01");
        } catch (IllegalStateException expected) {
            // a server that answers with no timestamp must not move the clock
        }
    }

    @Test
    public void theEmptySceneHasNoSchedule() {
        assertEquals("", HotelViewLanding.Scene.EMPTY.backgroundSchedule);
    }

    @Test
    public void theScheduleIsKeptOnlyWhenItIsAJsonArray() {
        assertEquals("[{\"from\":\"21:00\"}]", HotelViewLanding.Scene.normalizeJsonArray("[{\"from\":\"21:00\"}]", 4096));
        assertEquals("", HotelViewLanding.Scene.normalizeJsonArray("{\"from\":\"21:00\"}", 4096));
        assertEquals("", HotelViewLanding.Scene.normalizeJsonArray("not json", 4096));
        assertEquals("", HotelViewLanding.Scene.normalizeJsonArray("[1]", 2));
    }
}
