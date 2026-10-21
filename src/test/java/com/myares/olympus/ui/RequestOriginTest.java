package com.myares.olympus.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RequestOriginTest {

    @Test
    public void withoutProxyHeadersTheLocalListenerDescribesTheAddress() {
        RequestOrigin origin = RequestOrigin.of("192.168.1.20:8088", null, null, null, false, 8088);

        assertEquals("http://192.168.1.20:8088", origin.baseUrl());
        assertEquals("ws://192.168.1.20:2096", origin.socketUrl(false, 2096));
        assertFalse(origin.secure());
    }

    @Test
    public void forwardedProtoAndHostDescribeThePublicAddress() {
        RequestOrigin origin = RequestOrigin.of("10.0.0.5:8088", "https", "client.hotel.example", null, false, 8088);

        assertEquals("https://client.hotel.example", origin.baseUrl());
        assertEquals("wss://client.hotel.example:2096", origin.socketUrl(false, 2096));
        assertTrue(origin.secure());
    }

    @Test
    public void forwardedProtoAloneKeepsTheHostHeaderAndDropsTheInternalPort() {
        RequestOrigin origin = RequestOrigin.of("client.hotel.example", "https", null, null, false, 8088);

        assertEquals("https://client.hotel.example", origin.baseUrl());
    }

    @Test
    public void nonDefaultPublicPortComesFromTheForwardedHostOrPort() {
        assertEquals("https://client.hotel.example:8443",
                RequestOrigin.of("10.0.0.5:8088", "https", "client.hotel.example:8443", null, false, 8088).baseUrl());
        assertEquals("http://client.hotel.example:8081",
                RequestOrigin.of("10.0.0.5:8088", "http", "client.hotel.example", "8081", false, 8088).baseUrl());
        assertEquals("http://client.hotel.example",
                RequestOrigin.of("10.0.0.5:8088", "http", "client.hotel.example", "80", false, 8088).baseUrl());
    }

    @Test
    public void chainedProxiesUseTheFirstHop() {
        RequestOrigin origin = RequestOrigin.of("10.0.0.5:8088", "https, http", "client.hotel.example, cache.internal", null, false, 8088);

        assertEquals("https://client.hotel.example", origin.baseUrl());
    }

    @Test
    public void ipv6AndGarbageStaySane() {
        assertEquals("http://[::1]:8088", RequestOrigin.of("[::1]:8088", null, null, null, false, 8088).baseUrl());
        assertEquals("https://[2001:db8::1]:9443", RequestOrigin.of(null, "https", "[2001:db8::1]:9443", null, false, 8088).baseUrl());
        assertEquals("https://client.hotel.example", RequestOrigin.of(null, "HTTPS", "client.hotel.example", "nope", false, 8088).baseUrl());
        assertEquals("http://127.0.0.1:8088", RequestOrigin.of(null, null, null, null, false, 8088).baseUrl());
    }
}
