/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar;

/**
 * SnowWar match lifecycle (PROTOCOL.md "Game flow").
 */
public enum SnowWarGameState {
    WAITING_FOR_PLAYERS,
    PREPARING,
    RUNNING,
    ENDING,
    ENDED
}
