package com.myares.olympus.nickicons;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class NickIconPurchaseFailedComposer extends MessageComposer {
    private final String message;

    public NickIconPurchaseFailedComposer(String message) {
        this.message = message;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(NickIcons.PURCHASE_FAILED);
        this.response.appendString(this.message);

        return this.response;
    }
}
