package com.myares.olympus.hotlooks;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

public class HotLooksComposer extends MessageComposer {
    private final List<HotLooks.Look> looks;

    public HotLooksComposer(List<HotLooks.Look> looks) {
        this.looks = looks;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(HotLooks.HOT_LOOKS);
        this.response.appendInt(this.looks.size());
        for (HotLooks.Look look : this.looks) {
            this.response.appendString(look.gender);
            this.response.appendString(look.figure);
        }
        return this.response;
    }
}
