package com.myares.olympus.hotelview;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.custombadges.CustomBadgeException;

/** The answer to every upload chunk: the bytes held so far and whether the file is written, or the refusal code and message. */
public class ReceptionImageResultComposer extends MessageComposer {
    private final boolean success;
    private final String errorCode;
    private final String errorMessage;
    private final String name;
    private final int received;
    private final boolean complete;

    public static ReceptionImageResultComposer received(String name, int received, boolean complete) {
        return new ReceptionImageResultComposer(true, "", "", name, received, complete);
    }

    public static ReceptionImageResultComposer failed(String name, CustomBadgeException error) {
        return new ReceptionImageResultComposer(false, error.getCode(), error.getMessage(), name, 0, false);
    }

    private ReceptionImageResultComposer(boolean success, String errorCode, String errorMessage, String name, int received, boolean complete) {
        this.success = success;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.name = name;
        this.received = received;
        this.complete = complete;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(ReceptionImages.RESULT);
        this.response.appendBoolean(this.success);
        this.response.appendString(this.errorCode);
        this.response.appendString(this.errorMessage);
        this.response.appendString(this.name);
        this.response.appendInt(this.received);
        this.response.appendBoolean(this.complete);
        return this.response;
    }
}
