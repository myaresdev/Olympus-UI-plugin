/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

public class SnowStormGamesInformationComposer extends MessageComposer {

    private final int playersInQueue;
    private final int gamesPlayed;
    private final int minPlayers;
    private final boolean canEdit;

    public SnowStormGamesInformationComposer(int playersInQueue, int gamesPlayed, int minPlayers, boolean canEdit) {
        this.playersInQueue = playersInQueue;
        this.gamesPlayed = gamesPlayed;
        this.minPlayers = minPlayers;
        this.canEdit = canEdit;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowStormGamesInformationComposer);
        this.response.appendInt(this.playersInQueue);
        this.response.appendInt(this.gamesPlayed);
        // Minimum players needed to start (gamecenter.snowwar.players.min) so the
        // client can show an "awaiting players" state instead of a bare queue
        // count. Trailing int - old clients simply don't read it.
        this.response.appendInt(this.minPlayers);
        // Whether this user may build custom arenas (acc_snowwar_arena_build), so the
        // client can show the Edit button in the queue. Trailing boolean.
        this.response.appendBoolean(this.canEdit);
        return this.response;
    }
}
