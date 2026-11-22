package com.myares.olympus.nickicons;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/* USER_PREFIXES (7001): every prefix the player owns, with its active flag. */
public class UserPrefixesComposer extends MessageComposer {
    private final List<Prefixes.Prefix> owned;

    public UserPrefixesComposer(List<Prefixes.Prefix> owned) {
        this.owned = owned;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(NickIcons.USER_PREFIXES);
        write(this.response, this.owned);

        return this.response;
    }

    static void write(ServerMessage message, List<Prefixes.Prefix> owned) {
        message.appendInt(owned.size());

        for (Prefixes.Prefix prefix : owned) {
            Prefixes.writeLook(message, prefix);
            message.appendInt(prefix.active ? 1 : 0);
        }
    }
}
