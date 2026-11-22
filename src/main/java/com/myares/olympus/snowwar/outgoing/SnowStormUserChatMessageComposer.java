/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

public class SnowStormUserChatMessageComposer extends MessageComposer {

    private final int objectId;
    private final String message;

    public SnowStormUserChatMessageComposer(int objectId, String message) {
        this.objectId = objectId;
        this.message = message;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowStormUserChatMessageComposer);
        this.response.appendInt(this.objectId);
        this.response.appendString(this.message);
        return this.response;
    }
}
