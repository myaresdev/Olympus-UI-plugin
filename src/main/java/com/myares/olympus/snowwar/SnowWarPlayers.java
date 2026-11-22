/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Static registry of SnowWar-specific per-player state, keyed by userId (README 8.1).
 */
public final class SnowWarPlayers {

    private static final ConcurrentHashMap<Integer, SnowWarAttributes> ATTRIBUTES = new ConcurrentHashMap<>();

    private SnowWarPlayers() {}

    public static SnowWarAttributes get(int userId) {
        return ATTRIBUTES.computeIfAbsent(userId, id -> new SnowWarAttributes());
    }

    public static void remove(int userId) {
        ATTRIBUTES.remove(userId);
    }
}
