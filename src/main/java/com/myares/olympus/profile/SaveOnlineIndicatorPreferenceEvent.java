package com.myares.olympus.profile;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** Header 818: who gets the "friend came online" notification (0 everyone, 1 friends, 2 nobody). */
public class SaveOnlineIndicatorPreferenceEvent extends MessageHandler {
    public static final int HEADER = 818;

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        ProfilePrefs.saveOnlineIndicator(habbo.getHabboInfo().getId(), this.packet.readInt());
    }
}
