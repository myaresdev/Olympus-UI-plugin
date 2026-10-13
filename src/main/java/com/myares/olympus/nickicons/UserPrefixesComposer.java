package com.myares.olympus.nickicons;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/* USER_PREFIXES (7001) with no entries: prefixes are not sold on this hotel. */
public class UserPrefixesComposer extends MessageComposer {
    @Override
    protected ServerMessage composeInternal() {
        this.response.init(NickIcons.USER_PREFIXES);
        this.response.appendInt(0);

        return this.response;
    }
}
