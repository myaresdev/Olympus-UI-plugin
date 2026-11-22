/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.events;

import com.eu.habbo.messages.ServerMessage;

/**
 * Event type 3: avatar starts creating a snowball.
 */
public class SnowWarCreateSnowballEvent extends SnowWarGameEvent {

    private final int objectId;

    public SnowWarCreateSnowballEvent(int objectId) {
        super(TYPE_CREATE_SNOWBALL);
        this.objectId = objectId;
    }

    @Override
    protected void serializeFields(ServerMessage response) {
        response.appendInt(this.objectId);
    }
}
