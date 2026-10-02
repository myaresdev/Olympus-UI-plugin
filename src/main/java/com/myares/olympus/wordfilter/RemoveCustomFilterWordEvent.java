package com.myares.olympus.wordfilter;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** Header 1996: one word to remove. */
public class RemoveCustomFilterWordEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        String word = this.packet.readString();
        boolean removed = UserWordFilter.remove(habbo.getHabboInfo().getId(), word);

        this.client.sendResponse(new ModifyCustomFilterResultComposer(removed ? UserWordFilter.RESULT_REMOVED : UserWordFilter.RESULT_FAILED, UserWordFilter.normalize(word)));
    }
}
