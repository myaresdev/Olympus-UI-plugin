/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import com.myares.olympus.snowwar.SnowWarLeaderboardRepository;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/**
 * AIR Game2LeaderboardParser payload (all-time friends 47 / all-time total
 * 2594): unlike the weekly tables it carries no week header, only the page.
 */
public class SnowStormAllTimeLeaderboardComposer extends MessageComposer {

    private final int header;
    private final SnowWarLeaderboardRepository.Page page;

    public SnowStormAllTimeLeaderboardComposer(int header, SnowWarLeaderboardRepository.Page page) {
        this.header = header;
        this.page = page;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(this.header);
        this.response.appendInt(this.page.entries().size());
        for (SnowWarLeaderboardRepository.Entry entry : this.page.entries()) {
            this.response.appendInt(entry.userId());
            this.response.appendInt(entry.score());
            this.response.appendInt(entry.rank());
            this.response.appendString(entry.name());
            this.response.appendString(entry.figure());
            this.response.appendString(entry.gender());
        }
        this.response.appendInt(this.page.totalListSize());
        this.response.appendInt(this.page.gameTypeId());
        return this.response;
    }
}
