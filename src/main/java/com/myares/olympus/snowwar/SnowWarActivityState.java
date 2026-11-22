/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar;

/**
 * Avatar activity states (README 8.3). Timers are in subturns/frames.
 */
public enum SnowWarActivityState {
    NORMAL(0, 0),
    CREATING_SNOWBALL(1, SnowWarConstants.CREATING_TIMER),
    STUNNED(2, SnowWarConstants.STUNNED_TIMER),
    INVINCIBLE(3, SnowWarConstants.INVINCIBILITY_TIMER);

    private final int stateId;
    private final int timer;

    SnowWarActivityState(int stateId, int timer) {
        this.stateId = stateId;
        this.timer = timer;
    }

    public int getStateId() {
        return this.stateId;
    }

    public int getTimer() {
        return this.timer;
    }
}
