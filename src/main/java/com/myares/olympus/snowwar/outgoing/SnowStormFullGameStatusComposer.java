/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import java.util.List;
import com.myares.olympus.snowwar.objects.SnowWarGameObject;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

/**
 * Complete snapshot of the game state (PROTOCOL.md 5016).
 */
public class SnowStormFullGameStatusComposer extends MessageComposer {

    private final int turn;
    private final int checksum;
    private final int totalSecondsLeft;
    private final List<SnowWarGameObject> objects;

    public SnowStormFullGameStatusComposer(
            int turn, int checksum, int totalSecondsLeft, List<SnowWarGameObject> objects) {
        this.turn = turn;
        this.checksum = checksum;
        this.totalSecondsLeft = totalSecondsLeft;
        this.objects = objects;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowStormFullGameStatusComposer);
        this.response.appendInt(this.turn);
        this.response.appendInt(this.checksum);
        this.response.appendInt(this.totalSecondsLeft);
        this.response.appendInt(this.objects.size());

        for (SnowWarGameObject object : this.objects) {
            object.serialize(this.response);
        }

        return this.response;
    }
}
