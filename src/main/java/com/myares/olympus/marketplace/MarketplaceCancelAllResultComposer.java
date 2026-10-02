package com.myares.olympus.marketplace;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/** Header 1949: the cancelled offer ids, then whether the batch succeeded. */
public class MarketplaceCancelAllResultComposer extends MessageComposer {
    private final List<Integer> offerIds;
    private final boolean success;

    public MarketplaceCancelAllResultComposer(List<Integer> offerIds, boolean success) {
        this.offerIds = offerIds;
        this.success = success;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(MarketplaceBatch.CANCEL_ALL_RESULT);
        this.response.appendInt(this.offerIds.size());
        for (int id : this.offerIds) {
            this.response.appendInt(id);
        }
        this.response.appendBoolean(this.success);
        return this.response;
    }
}
