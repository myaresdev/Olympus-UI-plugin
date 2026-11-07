package com.myares.olympus.messenger;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class OlympusMessengerTest {
    @Test
    public void directKeyIsOrderIndependent() {
        assertEquals("2:10", OlympusMessenger.directKey(10, 2));
        assertEquals("2:10", OlympusMessenger.directKey(2, 10));
    }

    @Test
    public void storedMessageNeverCarriesNullMetadata() {
        assertEquals("", new StoredMessage(1, 1, 2, 0, "ciao", null, 0).metadata);
    }

    @Test
    public void headersMirrorTheRenderer() {
        assertEquals(4900, OlympusMessenger.REQUEST_CONVERSATIONS);
        assertEquals(4905, OlympusMessenger.CLEAR_CONVERSATION);
        assertEquals(4906, OlympusMessenger.MESSAGE_DELETED);
        assertEquals(120, OlympusMessenger.DELETE_WINDOW_SECONDS);
    }
}
