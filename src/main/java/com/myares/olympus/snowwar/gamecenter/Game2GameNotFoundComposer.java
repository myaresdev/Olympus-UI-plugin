/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.gamecenter;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

/** AIR Game2GameNotFoundMessageEvent (444): the requested game does not exist. */
public class Game2GameNotFoundComposer extends MessageComposer {

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.Game2GameNotFoundComposer);
        return this.response;
    }
}
