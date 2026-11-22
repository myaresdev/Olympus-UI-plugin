package com.myares.olympus.nickicons;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/* PREFIX_RECEIVED (7002): a prefix just bought, which the inventory adds to its list. */
public class PrefixReceivedComposer extends MessageComposer {
    private final Prefixes.Prefix prefix;

    public PrefixReceivedComposer(Prefixes.Prefix prefix) {
        this.prefix = prefix;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Prefixes.PREFIX_RECEIVED);
        Prefixes.writeLook(this.response, this.prefix);

        return this.response;
    }
}
