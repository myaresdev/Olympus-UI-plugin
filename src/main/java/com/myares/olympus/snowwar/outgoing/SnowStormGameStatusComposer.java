/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import java.util.List;
import com.myares.olympus.snowwar.events.SnowWarGameEvent;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

/**
 * Per-turn incremental update: 3 subturns of events plus the state checksum
 * (PROTOCOL.md 5015, README 13.6).
 */
public class SnowStormGameStatusComposer extends MessageComposer {

    private final int turn;
    private final int checksum;
    private final List<List<SnowWarGameEvent>> turnEventsList;

    public SnowStormGameStatusComposer(int turn, int checksum, List<List<SnowWarGameEvent>> turnEventsList) {
        this.turn = turn;
        this.checksum = checksum;
        this.turnEventsList = turnEventsList;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowStormGameStatusComposer);
        this.response.appendInt(this.turn);
        this.response.appendInt(this.checksum);
        this.response.appendInt(this.turnEventsList.size());

        for (List<SnowWarGameEvent> subturnEvents : this.turnEventsList) {
            this.response.appendInt(subturnEvents.size());

            for (SnowWarGameEvent event : subturnEvents) {
                event.serialize(this.response);
            }
        }

        return this.response;
    }
}
