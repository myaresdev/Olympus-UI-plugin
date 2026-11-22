/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.incoming;

import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Header 6014: the arena editor is closed. The manager releases this user's
 * matchmaking lock; once the last editor leaves, games may run again.
 */
public class SnowStormExitEditorEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo user = this.client.getHabbo();
        if (user == null) {
            return;
        }

        SnowWarManager.getInstance().exitEditor(user);
    }
}
