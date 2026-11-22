/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.events;

import com.eu.habbo.messages.ServerMessage;

/**
 * AIR event type 11: a machine generated a new snowball.
 */
public class SnowWarMachineAddSnowballEvent extends SnowWarGameEvent {

    private final int machineObjectId;

    public SnowWarMachineAddSnowballEvent(int machineObjectId) {
        super(TYPE_MACHINE_ADD_SNOWBALL);
        this.machineObjectId = machineObjectId;
    }

    @Override
    protected void serializeFields(ServerMessage response) {
        response.appendInt(this.machineObjectId);
    }
}
