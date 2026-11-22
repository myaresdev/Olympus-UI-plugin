/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

/**
 * Error codes: 1 = queue full, 2 = already in game, 3 = not enough players,
 * 4 = no tickets, 5 = internal error (PROTOCOL.md 5028).
 */
public class SnowStormGenericErrorComposer extends MessageComposer {

    private final int errorCode;

    public SnowStormGenericErrorComposer(int errorCode) {
        this.errorCode = errorCode;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowStormGenericErrorComposer);
        this.response.appendInt(this.errorCode);
        return this.response;
    }
}
