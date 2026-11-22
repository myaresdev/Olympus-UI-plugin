/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

public class SnowStormStartLobbyCounterComposer extends MessageComposer {

    private final int secondsUntilStart;

    public SnowStormStartLobbyCounterComposer(int secondsUntilStart) {
        this.secondsUntilStart = secondsUntilStart;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowStormStartLobbyCounterComposer);
        this.response.appendInt(this.secondsUntilStart);
        return this.response;
    }
}
