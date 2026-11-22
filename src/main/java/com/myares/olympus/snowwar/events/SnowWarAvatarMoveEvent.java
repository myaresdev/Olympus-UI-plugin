/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.events;

import com.eu.habbo.messages.ServerMessage;

/**
 * Event type 2: avatar starts/continues moving towards a world position.
 */
public class SnowWarAvatarMoveEvent extends SnowWarGameEvent {

    private final int objectId;
    private final int targetWorldX;
    private final int targetWorldY;

    public SnowWarAvatarMoveEvent(int objectId, int targetWorldX, int targetWorldY) {
        super(TYPE_AVATAR_MOVE);
        this.objectId = objectId;
        this.targetWorldX = targetWorldX;
        this.targetWorldY = targetWorldY;
    }

    @Override
    protected void serializeFields(ServerMessage response) {
        response.appendInt(this.objectId);
        response.appendInt(this.targetWorldX);
        response.appendInt(this.targetWorldY);
    }
}
