package com.myares.olympus.credits;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class CreditsChallengeComposer extends MessageComposer {
    private final String nonce;

    public CreditsChallengeComposer(String nonce) {
        this.nonce = nonce;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Credits.CHALLENGE);
        this.response.appendString(this.nonce);
        return this.response;
    }
}
