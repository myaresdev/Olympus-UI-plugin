package com.myares.olympus.nickicons;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/* ACTIVE_PREFIX_UPDATED (7003): the prefix now worn, or Prefix.NONE (id 0, empty look) when none is. */
public class ActivePrefixUpdatedComposer extends MessageComposer {
    private final Prefixes.Prefix prefix;

    public ActivePrefixUpdatedComposer(Prefixes.Prefix prefix) {
        this.prefix = prefix;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Prefixes.ACTIVE_PREFIX_UPDATED);
        Prefixes.writeLook(this.response, this.prefix);

        return this.response;
    }
}
