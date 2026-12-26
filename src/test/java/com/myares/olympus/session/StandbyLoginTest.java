package com.myares.olympus.session;

import com.eu.habbo.habbohotel.messenger.MessengerBuddy;
import com.eu.habbo.habbohotel.users.Habbo;
import io.netty.channel.Channel;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class StandbyLoginTest {
    @Test
    public void aFreshSocketIsNotPending() {
        EmbeddedChannel channel = new EmbeddedChannel();

        assertFalse(StandbyLogin.isPending(channel));
        assertFalse(StandbyLogin.takePending(channel));
    }

    @Test
    public void thePendingMarkIsTakenOnlyOnce() {
        EmbeddedChannel channel = new EmbeddedChannel();
        StandbyLogin.markPending(channel);

        assertTrue(StandbyLogin.isPending(channel));
        assertTrue(StandbyLogin.takePending(channel));
        assertFalse(StandbyLogin.isPending(channel));
        assertFalse(StandbyLogin.takePending(channel));
    }

    @Test
    public void theMarkBelongsToOneSocket() {
        EmbeddedChannel pending = new EmbeddedChannel();
        EmbeddedChannel other = new EmbeddedChannel();
        StandbyLogin.markPending(pending);

        assertFalse(StandbyLogin.isPending(other));
    }

    @Test
    public void noSessionIsNeverPending() {
        assertFalse(StandbyLogin.isPending((Channel) null));
        assertFalse(StandbyLogin.isPending((Habbo) null));
    }

    @Test
    public void theLoginIsCountedLaterOnlyOnAPendingSocket() {
        EmbeddedChannel channel = new EmbeddedChannel();

        assertFalse(StandbyLogin.holdLoginCount(channel));
        assertFalse(StandbyLogin.takeLoginCount(channel));

        StandbyLogin.markPending(channel);

        assertTrue(StandbyLogin.holdLoginCount(channel));
        assertTrue(StandbyLogin.takeLoginCount(channel));
        assertFalse(StandbyLogin.takeLoginCount(channel));
    }

    @Test
    public void aFriendWhoCameOnlineDuringTheWaitIsBroughtUpToDate() {
        MessengerBuddy buddy = new MessengerBuddy(7, "friend", "", (short) 0, 2);

        assertFalse(StandbyLogin.syncFriend(buddy, false, false));
        assertTrue(StandbyLogin.syncFriend(buddy, true, true));
        assertEquals(1, buddy.getOnline());
        assertTrue(buddy.inRoom());
        assertFalse(StandbyLogin.syncFriend(buddy, true, true));
        assertTrue(StandbyLogin.syncFriend(buddy, false, false));
        assertEquals(0, buddy.getOnline());
    }

    @Test
    public void aNewUserEntersHisHomeRoomWhateverTheStyle() {
        assertEquals(12, StandbyLogin.roomToEnter(false, false, 12, 5));
        assertEquals(0, StandbyLogin.roomToEnter(false, true, 0, 5));
    }

    @Test
    public void aReturningUserEntersARoomOnlyWithRetroStyle() {
        assertEquals(0, StandbyLogin.roomToEnter(true, false, 12, 5));
        assertEquals(12, StandbyLogin.roomToEnter(true, true, 12, 5));
        assertEquals(5, StandbyLogin.roomToEnter(true, true, 0, 5));
        assertEquals(0, StandbyLogin.roomToEnter(true, true, 0, 0));
    }
}
