package com.myares.olympus.messenger;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class MessengerMessageFailedComposer extends MessageComposer {
    private final int confirmationId;
    private final int errorCode;

    public MessengerMessageFailedComposer(int confirmationId, int errorCode) {
        this.confirmationId = confirmationId;
        this.errorCode = errorCode;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(OlympusMessenger.MESSAGE_FAILED);
        this.response.appendInt(this.confirmationId);
        this.response.appendInt(this.errorCode);

        return this.response;
    }
}
