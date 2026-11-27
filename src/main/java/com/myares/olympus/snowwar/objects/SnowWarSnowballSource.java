/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.objects;

import com.myares.olympus.snowwar.SnowWarAttributes;
import com.myares.olympus.snowwar.SnowWarConstants;

/**
 * What a player collects snowballs from. A pickup is reserved during the subturns and handed
 * over after the checksum of the turn, which still reads the count from before the pickup.
 * Position is in tile coordinates.
 */
public abstract class SnowWarSnowballSource extends SnowWarGameObject {

    protected final int x;
    protected final int y;
    protected int snowballCount;
    private int reservedPickups;

    protected SnowWarSnowballSource(int objectId, int x, int y, int snowballCount) {
        super(objectId);
        this.x = x;
        this.y = y;
        this.snowballCount = snowballCount;
    }

    public int getX() {
        return this.x;
    }

    public int getY() {
        return this.y;
    }

    public int getSnowballCount() {
        return this.snowballCount;
    }

    protected abstract boolean isAtPickupPosition(SnowWarAttributes attributes);

    public boolean canPlayerPickup(SnowWarAttributes attributes) {
        return this.isAtPickupPosition(attributes)
                && attributes.canPickUpSnowball()
                && this.snowballCount > this.reservedPickups;
    }

    public void reservePickup() {
        this.reservedPickups++;
    }

    public void transferReservedSnowballTo(SnowWarAttributes attributes) {
        if (this.reservedPickups > 0) {
            this.reservedPickups--;
        }
        if (this.snowballCount > 0 && attributes.getSnowballCount().get() < SnowWarConstants.MAX_SNOWBALLS) {
            this.snowballCount--;
            attributes.getSnowballCount().incrementAndGet();
        }
    }
}
