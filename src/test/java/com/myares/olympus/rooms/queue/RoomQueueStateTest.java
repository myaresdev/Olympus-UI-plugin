package com.myares.olympus.rooms.queue;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class RoomQueueStateTest {
    @Test
    public void normalVisitorsQueueInArrivalOrder() {
        RoomQueueState state = new RoomQueueState();

        assertEquals(1, state.enqueue(58, 10, false, "").position());
        assertEquals(2, state.enqueue(58, 11, false, "").position());
        assertEquals(3, state.enqueue(58, 12, false, "").position());
        assertEquals(3, state.size(58));
    }

    @Test
    public void clubMembersAreCountedAheadOfTheNormalLane() {
        RoomQueueState state = new RoomQueueState();
        state.enqueue(58, 10, false, "");
        state.enqueue(58, 11, false, "");

        RoomQueueState.Ahead club = state.enqueue(58, 20, true, "");
        assertEquals(1, club.club);
        assertEquals(0, club.normal);
        assertEquals(1, club.position());

        RoomQueueState.Ahead second = state.ahead(58, 11);
        assertEquals(1, second.club);
        assertEquals(2, second.normal);
        assertEquals(3, second.position());
    }

    @Test
    public void pollServesTheOldestClubMemberThenTheOldestNormalVisitor() {
        RoomQueueState state = new RoomQueueState();
        state.enqueue(58, 10, false, "");
        state.enqueue(58, 20, true, "pw");
        state.enqueue(58, 21, true, "");

        RoomQueueState.Entry first = state.pollNext(58);
        assertEquals(20, first.userId);
        assertEquals("pw", first.password);
        assertEquals(21, state.pollNext(58).userId);
        assertEquals(10, state.pollNext(58).userId);
        assertNull(state.pollNext(58));
        assertEquals(0, state.size(58));
    }

    @Test
    public void reEnqueuingForTheSameRoomKeepsThePlace() {
        RoomQueueState state = new RoomQueueState();
        state.enqueue(58, 10, false, "");
        state.enqueue(58, 11, false, "");

        assertEquals(1, state.enqueue(58, 10, false, "").position());
        assertEquals(2, state.size(58));
    }

    @Test
    public void enqueuingElsewhereLeavesThePreviousRoom() {
        RoomQueueState state = new RoomQueueState();
        state.enqueue(58, 10, false, "");
        state.enqueue(59, 10, false, "");

        assertEquals(0, state.size(58));
        assertEquals(1, state.size(59));
        assertEquals(Integer.valueOf(59), state.remove(10));
        assertNull(state.remove(10));
        assertTrue(state.users(59).isEmpty());
    }
}
