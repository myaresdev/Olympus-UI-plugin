package com.myares.olympus.ui;

import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpHeaders;

/**
 * Scheme, host and port the browser really used. Behind a reverse proxy or Cloudflare the
 * {@code Host} header and this server's own TLS say nothing about the public address, so the
 * {@code X-Forwarded-*} headers win when present.
 */
final class RequestOrigin {
    static final String FORWARDED_PROTO = "X-Forwarded-Proto";
    static final String FORWARDED_HOST = "X-Forwarded-Host";
    static final String FORWARDED_PORT = "X-Forwarded-Port";

    final String scheme;
    final String host;
    /** -1 when the public address uses the default port of its scheme. */
    final int port;

    RequestOrigin(String scheme, String host, int port) {
        this.scheme = scheme;
        this.host = host;
        this.port = port;
    }

    static RequestOrigin of(HttpHeaders headers, boolean localTls, int localPort) {
        return of(headers.get(HttpHeaderNames.HOST), headers.get(FORWARDED_PROTO), headers.get(FORWARDED_HOST),
                headers.get(FORWARDED_PORT), localTls, localPort);
    }

    static RequestOrigin of(String hostHeader, String forwardedProto, String forwardedHost, String forwardedPort,
                            boolean localTls, int localPort) {
        String proto = first(forwardedProto);
        String publicHost = first(forwardedHost);
        boolean forwarded = proto != null || publicHost != null;

        if (!forwarded) {
            return new RequestOrigin(localTls ? "https" : "http", DiscoveredDefaults.hostOf(hostHeader, "127.0.0.1"), localPort);
        }

        String scheme = proto == null ? (localTls ? "https" : "http") : proto.toLowerCase();
        String hostValue = publicHost != null ? publicHost : hostHeader;
        String host = DiscoveredDefaults.hostOf(hostValue, "127.0.0.1");
        int port = portOf(hostValue);
        if (port < 0) {
            port = parsePort(first(forwardedPort));
        }
        if (port == defaultPort(scheme)) {
            port = -1;
        }
        return new RequestOrigin(scheme, host, port);
    }

    boolean secure() {
        return "https".equals(scheme);
    }

    /** True when this server only saw its own local address, as behind a proxy that forwards no host. */
    boolean loopback() {
        return host.equalsIgnoreCase("localhost") || host.equals("127.0.0.1") || host.equals("::1");
    }

    /** {@code scheme://host[:port]} without trailing slash. */
    String baseUrl() {
        return scheme + "://" + bracketed(host) + (port < 0 ? "" : ":" + port);
    }

    String socketUrl(boolean wsTls, int wsPort) {
        return (wsTls || secure() ? "wss" : "ws") + "://" + bracketed(host) + ":" + wsPort;
    }

    static String bracketed(String host) {
        return host.indexOf(':') >= 0 ? "[" + host + "]" : host;
    }

    private static int defaultPort(String scheme) {
        return "https".equals(scheme) ? 443 : 80;
    }

    /** Proxies chain values with commas; the first one is the client-facing hop. */
    private static String first(String header) {
        if (header == null) {
            return null;
        }
        int comma = header.indexOf(',');
        String value = (comma < 0 ? header : header.substring(0, comma)).trim();
        return value.isEmpty() ? null : value;
    }

    private static int portOf(String hostHeader) {
        if (hostHeader == null) {
            return -1;
        }
        String value = hostHeader.trim();
        int start = value.startsWith("[") ? value.indexOf(']') : 0;
        int colon = start < 0 ? -1 : value.indexOf(':', start);
        return colon < 0 ? -1 : parsePort(value.substring(colon + 1));
    }

    private static int parsePort(String value) {
        if (value == null) {
            return -1;
        }
        try {
            int port = Integer.parseInt(value.trim());
            return port > 0 && port <= 65535 ? port : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
