package com.myares.olympus.custombadges;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.custombadges.CustomBadges.CustomBadge;

/** One reply for save and delete: either the resulting badge or the refusal code and message. */
public class CustomBadgeResultComposer extends MessageComposer {
    private final int action;
    private final CustomBadge badge;
    private final String errorCode;
    private final String errorMessage;

    public static CustomBadgeResultComposer saved(CustomBadge badge) {
        return new CustomBadgeResultComposer(CustomBadges.ACTION_SAVE, badge, "", "");
    }

    public static CustomBadgeResultComposer deleted(String badgeId) {
        return new CustomBadgeResultComposer(CustomBadges.ACTION_DELETE, new CustomBadges.CustomBadge(0, 0, badgeId, "", "", 0, 0), "", "");
    }

    public static CustomBadgeResultComposer failed(int action, CustomBadgeException error) {
        return new CustomBadgeResultComposer(action, null, error.getCode(), error.getMessage());
    }

    private CustomBadgeResultComposer(int action, CustomBadge badge, String errorCode, String errorMessage) {
        this.action = action;
        this.badge = badge;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(CustomBadges.RESULT);
        this.response.appendInt(this.action);
        this.response.appendBoolean(this.badge != null);
        this.response.appendString(this.errorCode);
        this.response.appendString(this.errorMessage);
        CustomBadgesComposer.appendBadge(this.response, this.badge != null ? this.badge : new CustomBadges.CustomBadge(0, 0, "", "", "", 0, 0));
        return this.response;
    }
}
