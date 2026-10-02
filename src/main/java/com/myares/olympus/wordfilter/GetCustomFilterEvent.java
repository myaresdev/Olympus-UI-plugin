package com.myares.olympus.wordfilter;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** Header 145: the client asks for its personal word filter list. */
public class GetCustomFilterEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        this.client.sendResponse(new CustomFilterResultComposer(UserWordFilter.of(habbo.getHabboInfo().getId())));
    }
}
