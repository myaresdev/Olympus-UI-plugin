/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

public class SnowStormOnStageRunningComposer extends MessageComposer {

    private final int totalSecondsLeft;

    public SnowStormOnStageRunningComposer(int totalSecondsLeft) {
        this.totalSecondsLeft = totalSecondsLeft;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowStormOnStageRunningComposer);
        this.response.appendInt(this.totalSecondsLeft);
        return this.response;
    }
}
