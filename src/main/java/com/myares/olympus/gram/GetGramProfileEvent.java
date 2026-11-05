package com.myares.olympus.gram;

import com.eu.habbo.messages.incoming.MessageHandler;

public class GetGramProfileEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        GramProfile profile = Gram.profile(this.client.getHabbo().getHabboInfo().getId(), this.packet.readInt());

        if (profile != null) this.client.sendResponse(new GramProfileComposer(profile));
    }
}
