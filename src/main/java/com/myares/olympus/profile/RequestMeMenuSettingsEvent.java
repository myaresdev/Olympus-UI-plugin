package com.myares.olympus.profile;

import com.eu.habbo.messages.incoming.MessageHandler;

/** Replaces Arcturus' handler (2388) so the settings packet carries the trailing preference block. */
public class RequestMeMenuSettingsEvent extends MessageHandler {
    public static final int HEADER = 2388;

    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        this.client.sendResponse(new OlympusMeMenuSettingsComposer(this.client.getHabbo()));
    }
}
