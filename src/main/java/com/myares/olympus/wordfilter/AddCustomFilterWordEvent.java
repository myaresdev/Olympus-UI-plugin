package com.myares.olympus.wordfilter;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** Header 68: one word to add; the result (3333) tells the client whether it made it onto the list. */
public class AddCustomFilterWordEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        String word = this.packet.readString();
        boolean added = UserWordFilter.add(habbo.getHabboInfo().getId(), word);

        this.client.sendResponse(new ModifyCustomFilterResultComposer(added ? UserWordFilter.RESULT_ADDED : UserWordFilter.RESULT_FAILED, UserWordFilter.normalize(word)));
    }
}
