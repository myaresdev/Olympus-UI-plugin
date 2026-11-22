/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.events;

import com.eu.habbo.messages.ServerMessage;

/**
 * AIR event type 12: a machine or pile transferred a snowball to an avatar.
 */
public class SnowWarMachineTransferSnowballEvent extends SnowWarGameEvent {

    private final int avatarObjectId;
    private final int sourceObjectId;

    public SnowWarMachineTransferSnowballEvent(int avatarObjectId, int sourceObjectId) {
        super(TYPE_MACHINE_TRANSFER_SNOWBALL);
        this.avatarObjectId = avatarObjectId;
        this.sourceObjectId = sourceObjectId;
    }

    @Override
    protected void serializeFields(ServerMessage response) {
        response.appendInt(this.avatarObjectId);
        response.appendInt(this.sourceObjectId);
    }
}
