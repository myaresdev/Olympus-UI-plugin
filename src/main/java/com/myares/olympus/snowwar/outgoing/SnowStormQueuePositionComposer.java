/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

public class SnowStormQueuePositionComposer extends MessageComposer {

    private final int position;
    private final int queueSize;

    public SnowStormQueuePositionComposer(int position, int queueSize) {
        this.position = position;
        this.queueSize = queueSize;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowStormQueuePositionComposer);
        this.response.appendInt(this.position);
        this.response.appendInt(this.queueSize);
        return this.response;
    }
}
