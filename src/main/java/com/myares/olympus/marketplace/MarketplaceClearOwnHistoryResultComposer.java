package com.myares.olympus.marketplace;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/** Header 175: one flag, whether the requested tab was cleared. */
public class MarketplaceClearOwnHistoryResultComposer extends MessageComposer {
    private final boolean success;

    public MarketplaceClearOwnHistoryResultComposer(boolean success) {
        this.success = success;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(MarketplaceBatch.CLEAR_OWN_HISTORY_RESULT);
        this.response.appendBoolean(this.success);
        return this.response;
    }
}
