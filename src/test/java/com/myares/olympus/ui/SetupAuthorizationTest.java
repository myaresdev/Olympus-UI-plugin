package com.myares.olympus.ui;

import org.junit.Test;

import java.net.InetSocketAddress;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SetupAuthorizationTest {
    private static final InetSocketAddress LOOPBACK = new InetSocketAddress("127.0.0.1", 50000);
    private static final InetSocketAddress LAN = new InetSocketAddress("192.168.1.20", 50000);

    @Test
    public void loopbackNeedsTheTokenToo() {
        SetupAuthorization auth = new SetupAuthorization("secret");

        assertFalse(auth.allows(LOOPBACK, null));
        assertFalse(auth.allows(new InetSocketAddress("::1", 1), ""));
        assertTrue(auth.allows(LOOPBACK, "secret"));
        assertFalse(auth.allows(LAN, null));
        assertFalse(auth.allows(null, null));
    }

    @Test
    public void remoteNeedsTheExactToken() {
        SetupAuthorization auth = new SetupAuthorization("secret");

        assertTrue(auth.allows(LAN, "secret"));
        assertTrue(auth.allows(LAN, " secret "));
        assertFalse(auth.allows(LAN, "Secret"));
        assertFalse(auth.allows(LAN, "secret2"));
    }

    @Test
    public void generatedTokensAreLongRandomAndUrlSafe() {
        String a = new SetupAuthorization().token();
        String b = new SetupAuthorization().token();

        assertEquals(24, a.length());
        assertTrue(a.matches("[a-z2-9]+"));
        assertFalse(a.equals(b));
    }

    @Test
    public void sessionsIssuedAfterAPasswordCheckExpire() {
        SetupAuthorization authorization = new SetupAuthorization("fixed-token");
        InetSocketAddress remote = new InetSocketAddress("203.0.113.9", 55000);
        long now = 1_000_000L;
        String session = authorization.issueSession(now);

        assertTrue(authorization.allows(remote, session, now + 1));
        assertTrue(authorization.allows(remote, " " + session + " ", now + SetupAuthorization.SESSION_TTL_MS - 1));
        assertFalse(authorization.allows(remote, session, now + SetupAuthorization.SESSION_TTL_MS));
        assertFalse(authorization.allows(remote, "fixed-token-but-wrong", now));
        assertTrue(authorization.allows(remote, "fixed-token", now));
    }
}
