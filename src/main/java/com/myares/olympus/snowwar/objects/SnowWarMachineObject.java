/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.objects;

import com.myares.olympus.snowwar.SnowWarAttributes;
import com.myares.olympus.snowwar.SnowWarConstants;
import com.myares.olympus.snowwar.SnowWarMath;
import com.eu.habbo.messages.ServerMessage;

/**
 * Snowball machine / dispenser (README 9.4). Position is in TILE coordinates.
 */
public class SnowWarMachineObject extends SnowWarSnowballSource {

    private int generatorTimer = SnowWarConstants.MACHINE_SNOWBALL_GENERATOR_TIME;

    public SnowWarMachineObject(int objectId, int x, int y) {
        super(objectId, x, y, 0);
    }

    public void addSnowball() {
        this.snowballCount++;
    }

    /**
     * Advances the generator by one subturn. Returns true when a new
     * snowball should be generated this frame.
     */
    public boolean processGeneratorTick() {
        if (this.generatorTimer > 0) {
            this.generatorTimer--;
            return false;
        }

        this.generatorTimer = SnowWarConstants.MACHINE_SNOWBALL_GENERATOR_TIME;
        return this.canGenerateSnowball();
    }

    public boolean canGenerateSnowball() {
        return this.snowballCount < SnowWarConstants.MACHINE_MAX_SNOWBALL_CAPACITY;
    }

    @Override
    protected boolean isAtPickupPosition(SnowWarAttributes attributes) {
        return attributes.getCurrentPosition().getX() == this.x
                && attributes.getCurrentPosition().getY() == this.y + 1;
    }

    public boolean testCollision(SnowWarSnowballObject ball) {
        return ball.getHeight() < SnowWarConstants.MACHINE_RADIUS
                && SnowWarMath.circlesOverlap(
                        ball.getLocH(),
                        ball.getLocV(),
                        SnowWarConstants.SNOWBALL_RADIUS,
                        SnowWarMath.tileToWorld(this.x),
                        SnowWarMath.tileToWorld(this.y),
                        SnowWarConstants.MACHINE_RADIUS);
    }

    @Override
    public int[] getChecksumValues() {
        return new int[] {
            SnowWarConstants.OBJECT_TYPE_MACHINE,
            this.objectId,
            SnowWarMath.tileToWorld(this.x),
            SnowWarMath.tileToWorld(this.y),
            this.snowballCount
        };
    }

    @Override
    public void serialize(ServerMessage response) {
        response.appendInt(SnowWarConstants.OBJECT_TYPE_MACHINE);
        response.appendInt(this.objectId);
        response.appendInt(SnowWarMath.tileToWorld(this.x));
        response.appendInt(SnowWarMath.tileToWorld(this.y));
        response.appendInt(this.snowballCount);
    }

    @Override
    public boolean isAlive() {
        return true;
    }
}
