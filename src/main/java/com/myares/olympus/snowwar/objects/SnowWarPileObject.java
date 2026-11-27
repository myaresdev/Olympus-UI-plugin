/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.objects;

import com.myares.olympus.snowwar.SnowWarAttributes;
import com.myares.olympus.snowwar.SnowWarConstants;
import com.myares.olympus.snowwar.SnowWarMath;
import com.eu.habbo.messages.ServerMessage;

/** A finite official {@code snst_ballpile}. Position is in tile coordinates. */
public class SnowWarPileObject extends SnowWarSnowballSource {

    public SnowWarPileObject(int objectId, int x, int y) {
        super(objectId, x, y, SnowWarConstants.PILE_MAX_SNOWBALL_CAPACITY);
    }

    @Override
    protected boolean isAtPickupPosition(SnowWarAttributes attributes) {
        int distance = Math.abs(attributes.getCurrentPosition().getX() - this.x)
                + Math.abs(attributes.getCurrentPosition().getY() - this.y);
        return distance == 1;
    }

    @Override
    public int[] getChecksumValues() {
        return new int[] {
            SnowWarConstants.OBJECT_TYPE_PILE,
            this.objectId,
            SnowWarMath.tileToWorld(this.x),
            SnowWarMath.tileToWorld(this.y),
            SnowWarConstants.PILE_MAX_SNOWBALL_CAPACITY,
            this.snowballCount
        };
    }

    @Override
    public void serialize(ServerMessage response) {
        response.appendInt(SnowWarConstants.OBJECT_TYPE_PILE);
        response.appendInt(this.objectId);
        response.appendInt(SnowWarMath.tileToWorld(this.x));
        response.appendInt(SnowWarMath.tileToWorld(this.y));
        response.appendInt(SnowWarConstants.PILE_MAX_SNOWBALL_CAPACITY);
        response.appendInt(this.snowballCount);
    }

    @Override
    public boolean isAlive() {
        // Empty piles remain synchronized so reconnecting clients render their
        // final depleted state; only their pickup zone becomes inactive.
        return true;
    }
}
