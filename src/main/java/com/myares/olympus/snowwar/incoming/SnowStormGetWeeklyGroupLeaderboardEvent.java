/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.incoming;

import com.myares.olympus.snowwar.SnowWarHeaders;

/** AIR WeeklyGroupLeaderboardTable (2691): the per-week guild ranking. */
public class SnowStormGetWeeklyGroupLeaderboardEvent extends SnowStormLeaderboardEvent {
    @Override
    protected boolean weekly() {
        return true;
    }

    @Override
    protected boolean friendsOnly() {
        return false;
    }

    @Override
    protected boolean groups() {
        return true;
    }

    @Override
    protected int responseHeader() {
        return SnowWarHeaders.Game2WeeklyGroupLeaderboardComposer;
    }
}
