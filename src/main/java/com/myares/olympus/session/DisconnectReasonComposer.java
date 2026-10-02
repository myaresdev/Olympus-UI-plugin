package com.myares.olympus.session;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/**
 * Header 4000 (DisconnectReason): one int the client shows on the reconnect screen instead of
 * retrying. Arcturus 3.5.5 drops the socket without it; this goes out right before the dispose.
 */
public class DisconnectReasonComposer extends MessageComposer {
    public static final int HEADER = 4000;

    public static final int JUST_BANNED = 1;
    public static final int CONCURRENT_LOGIN = 2;
    public static final int HOTEL_CLOSED = 12;

    private final int reason;

    public DisconnectReasonComposer(int reason) {
        this.reason = reason;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(HEADER);
        this.response.appendInt(this.reason);
        return this.response;
    }
}
