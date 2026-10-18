package com.myares.olympus.wheel;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/** The winning prize id; the reward was already granted server-side, the client only animates. */
public final class WheelResultComposer extends MessageComposer {
    private final int prizeId;

    public WheelResultComposer(int prizeId) {
        this.prizeId = prizeId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(WheelManager.WHEEL_RESULT);
        this.response.appendInt(this.prizeId);
        return this.response;
    }
}
