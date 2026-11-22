/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.gamecenter;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

/**
 * AIR Game2UserBlockedMessageEvent (3508): the remaining seconds of the
 * leave-game block, counted down on the play button.
 */
public class Game2UserBlockedComposer extends MessageComposer {

    private final int playerBlockLength;

    public Game2UserBlockedComposer(int playerBlockLength) {
        this.playerBlockLength = playerBlockLength;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.Game2UserBlockedComposer);
        this.response.appendInt(this.playerBlockLength);
        return this.response;
    }

    public int getPlayerBlockLength() {
        return playerBlockLength;
    }
}
