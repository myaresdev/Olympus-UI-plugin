package com.myares.olympus.websocket;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Immutable, parsed once per config load instead of splitting the CSV on every handshake.
 * Entries: exact host, {@code *.example.com} (subdomains and the apex), or {@code *} for anything.
 */
public final class OriginWhitelist {
    private final boolean any;
    private final Set<String> hosts;
    private final List<String> suffixes;

    private OriginWhitelist(boolean any, Set<String> hosts, List<String> suffixes) {
        this.any = any;
        this.hosts = hosts;
        this.suffixes = suffixes;
    }

    public static OriginWhitelist parse(String csv) {
        boolean any = false;
        Set<String> hosts = new HashSet<>();
        List<String> suffixes = new ArrayList<>();

        for (String raw : csv.split(",")) {
            String entry = normalize(raw);
            if (entry.isEmpty()) {
                continue;
            }
            if (entry.equals("*")) {
                any = true;
            } else if (entry.startsWith("*.")) {
                String apex = entry.substring(2);
                hosts.add(apex);
                suffixes.add("." + apex);
            } else {
                hosts.add(entry);
            }
        }

        return new OriginWhitelist(any, hosts, suffixes);
    }

    public boolean allows(String host) {
        if (any) {
            return true;
        }
        if (host == null || host.isEmpty()) {
            return false;
        }
        if (hosts.contains(host)) {
            return true;
        }
        for (String suffix : suffixes) {
            if (host.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    /** Host part of an Origin header value, lower-cased and without a leading {@code www.}; null if unparsable. */
    public static String hostOf(String origin) {
        if (origin == null) {
            return null;
        }
        try {
            String host = new URI(origin.trim()).getHost();
            return host == null ? null : normalize(host);
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private static String normalize(String host) {
        String value = host.trim().toLowerCase(Locale.ROOT);
        return value.startsWith("www.") ? value.substring(4) : value;
    }
}
