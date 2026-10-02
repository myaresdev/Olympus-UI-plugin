package com.myares.olympus.websocket;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class OriginWhitelistTest {

    @Test
    public void exactHostsMatchCaseInsensitivelyAndIgnoreWww() {
        OriginWhitelist list = OriginWhitelist.parse("localhost, Hotel.example");

        assertTrue(list.allows("localhost"));
        assertTrue(list.allows(OriginWhitelist.hostOf("https://www.hotel.EXAMPLE:8080")));
        assertFalse(list.allows("evil.example"));
    }

    @Test
    public void wildcardCoversSubdomainsAndApex() {
        OriginWhitelist list = OriginWhitelist.parse("*.hotel.example");

        assertTrue(list.allows("hotel.example"));
        assertTrue(list.allows("play.hotel.example"));
        assertFalse(list.allows("nothotel.example"));
        assertFalse(list.allows("hotel.example.evil"));
    }

    @Test
    public void starAllowsEverythingIncludingMissingOrigin() {
        OriginWhitelist list = OriginWhitelist.parse("*");

        assertTrue(list.allows("anything"));
        assertTrue(list.allows(null));
    }

    @Test
    public void missingOrBrokenOriginIsRejectedByDefault() {
        OriginWhitelist list = OriginWhitelist.parse("localhost");

        assertNull(OriginWhitelist.hostOf(null));
        assertNull(OriginWhitelist.hostOf("not a url"));
        assertFalse(list.allows(null));
        assertFalse(list.allows(""));
    }

    @Test
    public void hostOfStripsSchemePortAndWww() {
        assertEquals("127.0.0.1", OriginWhitelist.hostOf("http://127.0.0.1:3000"));
        assertEquals("hotel.example", OriginWhitelist.hostOf("https://www.hotel.example"));
    }
}
