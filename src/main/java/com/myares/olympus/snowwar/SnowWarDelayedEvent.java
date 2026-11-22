/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar;

import com.myares.olympus.snowwar.objects.SnowWarSnowballObject;

/**
 * A collision result that is detected during the subturns but only applied
 * AFTER the checksum has been calculated (README 12.3, 15.2).
 */
public class SnowWarDelayedEvent {

    private final SnowWarDelayedEventType type;
    private final SnowWarGamePlayer player;
    private final SnowWarSnowballObject ball;

    public SnowWarDelayedEvent(SnowWarDelayedEventType type, SnowWarGamePlayer player, SnowWarSnowballObject ball) {
        this.type = type;
        this.player = player;
        this.ball = ball;
    }

    public SnowWarDelayedEventType getType() {
        return this.type;
    }

    public SnowWarGamePlayer getPlayer() {
        return this.player;
    }

    public SnowWarSnowballObject getBall() {
        return this.ball;
    }
}
