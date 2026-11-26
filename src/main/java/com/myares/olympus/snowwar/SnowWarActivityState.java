/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar;

/**
 * Avatar activity states (README 8.3).
 */
public enum SnowWarActivityState {
    NORMAL(0),
    CREATING_SNOWBALL(1),
    STUNNED(2),
    INVINCIBLE(3);

    private final int stateId;

    SnowWarActivityState(int stateId) {
        this.stateId = stateId;
    }

    public int getStateId() {
        return this.stateId;
    }
}
