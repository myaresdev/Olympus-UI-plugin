package com.myares.olympus.profile;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboManager;
import com.eu.habbo.messages.incoming.MessageHandler;

/** Replaces Arcturus' handler (3265) so the profile carries the trailing blocks. */
public class RequestUserProfileEvent extends MessageHandler {
    public static final int HEADER = 3265;

    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        int habboId = this.packet.readInt();
        Habbo habbo = Emulator.getGameEnvironment().getHabboManager().getHabbo(habboId);

        if (habbo != null) {
            this.client.sendResponse(new OlympusUserProfileComposer(habbo, this.client));
            return;
        }

        this.client.sendResponse(new OlympusUserProfileComposer(HabboManager.getOfflineHabboInfo(habboId), this.client));
    }
}
