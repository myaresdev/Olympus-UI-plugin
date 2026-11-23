package com.myares.olympus.badges;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.custombadges.CustomBadgeException;

/** One reply for the rarity change and the upload: the badge and its manual rarity, or the refusal code and message. */
public class BadgeAdminResultComposer extends MessageComposer {
    private final int action;
    private final boolean success;
    private final String errorCode;
    private final String errorMessage;
    private final String badgeCode;
    private final String manualRarity;

    public static BadgeAdminResultComposer done(int action, String badgeCode, String manualRarity) {
        return new BadgeAdminResultComposer(action, true, "", "", badgeCode, manualRarity);
    }

    public static BadgeAdminResultComposer failed(int action, String badgeCode, CustomBadgeException error) {
        return new BadgeAdminResultComposer(action, false, error.getCode(), error.getMessage(), badgeCode, "");
    }

    private BadgeAdminResultComposer(int action, boolean success, String errorCode, String errorMessage, String badgeCode, String manualRarity) {
        this.action = action;
        this.success = success;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.badgeCode = badgeCode;
        this.manualRarity = manualRarity;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(BadgeAdmin.RESULT);
        this.response.appendInt(this.action);
        this.response.appendBoolean(this.success);
        this.response.appendString(this.errorCode);
        this.response.appendString(this.errorMessage);
        this.response.appendString(this.badgeCode);
        this.response.appendString(this.manualRarity);
        return this.response;
    }
}
