package com.myares.olympus.profile;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Header 1226: menu button, inspect button, play test mode, an int the client sends as 0, wired
 * whisper disabled, show all notifications, ui style. Only the whisper switch is a server-side
 * preference; the rest stays in the client.
 */
public class SaveWiredMenuSettingsEvent extends MessageHandler {
    public static final int HEADER = 1226;

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        this.packet.readBoolean();
        this.packet.readBoolean();
        this.packet.readBoolean();
        this.packet.readInt();
        boolean wiredWhisperDisabled = this.packet.readBoolean();

        ProfilePrefs.saveWiredWhisperDisabled(habbo.getHabboInfo().getId(), wiredWhisperDisabled);
    }
}
