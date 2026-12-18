package com.myares.olympus.events;

import com.eu.habbo.messages.ServerMessage;
import io.netty.buffer.ByteBuf;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static com.myares.olympus.PacketReader.readString;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class EventsScheduleTest {
    private static final int NOON = 1_800_000_000 - Math.floorMod(1_800_000_000, 3600);

    private static ByteBuf body(ServerMessage message, int header) {
        ByteBuf buf = message.get();
        assertEquals(buf.readableBytes() - 4, buf.readInt());
        assertEquals(header, buf.readShort());
        return buf;
    }

    @Test
    public void aSlotStartsOnTheHour() {
        assertEquals(NOON, EventsSchedule.slotStart(NOON));
        assertEquals(NOON, EventsSchedule.slotStart(NOON + 3599));
        assertEquals(NOON + 3600, EventsSchedule.slotStart(NOON + 3600));
    }

    @Test
    public void theRunningHourCanBeScheduledAPastOneCannot() {
        int now = NOON + 1800;

        assertTrue(EventsSchedule.isSchedulable(NOON, now));
        assertTrue(EventsSchedule.isSchedulable(NOON + 3600, now));
        assertFalse(EventsSchedule.isSchedulable(NOON - 3600, now));
        assertFalse(EventsSchedule.isSchedulable(NOON + 60, now));
        assertFalse(EventsSchedule.isSchedulable(NOON + (EventsSchedule.MAX_DAYS_AHEAD + 1) * EventsSchedule.DAY, now));
    }

    @Test
    public void titlesLoseControlCharactersAndExtraSpaces() {
        assertEquals("Floor is Lava", EventsSchedule.cleanTitle("  Floor\tis\n\nLava  "));
        assertEquals("", EventsSchedule.cleanTitle(null));
        assertEquals("", EventsSchedule.cleanTitle(" \n "));
        assertEquals(EventsSchedule.MAX_TITLE, EventsSchedule.cleanTitle(new String(new char[80]).replace('\0', 'a')).length());
    }

    @Test
    public void theLiveEventIsTheOneOfTheRunningHour() {
        EventsSchedule.Entry past = new EventsSchedule.Entry(NOON - 3600, "Past", 1, "a", "", 0);
        EventsSchedule.Entry running = new EventsSchedule.Entry(NOON, "Running", 2, "b", "", 9);
        List<EventsSchedule.Entry> entries = Arrays.asList(past, running);

        assertSame(running, EventsSchedule.liveOf(entries, NOON));
        assertSame(running, EventsSchedule.liveOf(entries, NOON + 3599));
        assertNull(EventsSchedule.liveOf(entries, NOON + 3600));
        assertNull(EventsSchedule.liveOf(Collections.<EventsSchedule.Entry>emptyList(), NOON));
    }

    @Test
    public void requestsStartOverWithAnEventAndExpireAfterADay() {
        assertEquals(NOON - 600, EventsSchedule.requestsSince(NOON - 600, NOON));
        assertEquals(NOON - EventsSchedule.DAY, EventsSchedule.requestsSince(0, NOON));
        assertEquals(NOON - EventsSchedule.DAY, EventsSchedule.requestsSince(NOON - 3 * EventsSchedule.DAY, NOON));
    }

    @Test
    public void theScheduleIsDayRightsRequestsThenEntries() {
        ServerMessage message = new ServerMessage(EventsSchedule.SCHEDULE);
        EventsScheduleComposer.write(message, NOON, true, 4, false,
                Collections.singletonList(new EventsSchedule.Entry(NOON + 3600, "Floor is Lava", 7, "Renzo", "hd-180-1", 42)));
        ByteBuf buf = body(message, EventsSchedule.SCHEDULE);

        try {
            assertEquals(NOON, buf.readInt());
            assertTrue(buf.readBoolean());
            assertEquals(4, buf.readInt());
            assertFalse(buf.readBoolean());
            assertEquals(1, buf.readInt());
            assertEquals(NOON + 3600, buf.readInt());
            assertEquals("Floor is Lava", readString(buf));
            assertEquals(7, buf.readInt());
            assertEquals("Renzo", readString(buf));
            assertEquals("hd-180-1", readString(buf));
            assertEquals(42, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void aHostThatNoLongerExistsIsSentWithEmptyNameAndFigure() {
        EventsSchedule.Entry entry = new EventsSchedule.Entry(NOON, "Orphan", 7, null, null, 0);

        assertEquals("", entry.hostName);
        assertEquals("", entry.hostFigure);
    }
}
