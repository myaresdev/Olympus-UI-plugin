/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.incoming;

import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Header 6010: a permitted user (acc_snowwar_arena_build, highest rank by default) opens the
 * in-game arena editor - either from a running game or straight from the queue.
 * The manager takes the player out of any game/queue, freezes matchmaking and
 * ends every running game (nothing may tick behind the editor), then sends the
 * editor the current arena map to edit. The client switches to edit mode and
 * publishes changes with the save-editor packet (6011).
 */
public class SnowStormEditRoomEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo user = this.client.getHabbo();
        if (user == null || !user.hasPermission(SnowWarManager.BUILD_PERMISSION)) {
            return;
        }

        SnowWarManager.getInstance().enterEditor(user);
    }
}
