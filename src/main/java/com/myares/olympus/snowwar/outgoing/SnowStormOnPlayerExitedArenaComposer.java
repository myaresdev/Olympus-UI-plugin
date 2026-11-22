/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

public class SnowStormOnPlayerExitedArenaComposer extends MessageComposer {

    private final int objectId;
    private final int userId;

    public SnowStormOnPlayerExitedArenaComposer(int objectId, int userId) {
        this.objectId = objectId;
        this.userId = userId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowStormOnPlayerExitedArenaComposer);
        this.response.appendInt(this.objectId);
        this.response.appendInt(this.userId);
        return this.response;
    }
}
