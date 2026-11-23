package com.myares.olympus.badges;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class BadgeAdminPageComposer extends MessageComposer {
    private final BadgeAdmin.Page page;
    private final boolean uploadEnabled;

    public BadgeAdminPageComposer(BadgeAdmin.Page page, boolean uploadEnabled) {
        this.page = page;
        this.uploadEnabled = uploadEnabled;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(BadgeAdmin.PAGE);
        this.response.appendString(this.page.query);
        this.response.appendString(this.page.filter);
        this.response.appendInt(this.page.page);
        this.response.appendInt(this.page.pages);
        this.response.appendInt(this.page.total);
        this.response.appendBoolean(this.uploadEnabled);

        this.response.appendInt(this.page.entries.size());
        for (BadgeAdmin.Entry entry : this.page.entries) {
            this.response.appendString(entry.badgeCode);
            this.response.appendInt(entry.ownerCount);
            this.response.appendString(entry.autoRarity);
            this.response.appendString(entry.manualRarity);
        }

        return this.response;
    }
}
