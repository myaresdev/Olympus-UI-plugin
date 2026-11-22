/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.gamecenter;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

/**
 * AIR Game2GameCancelledMessageEvent (3493): the lobby was dropped before the
 * match started; the official handler calls gameCancelled(false).
 */
public class Game2GameCancelledComposer extends MessageComposer {

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.Game2GameCancelledComposer);
        return this.response;
    }
}
