package com.myares.olympus.badges;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/** query, filter ("" | manual | owned), zero-based page. */
public class RequestBadgeAdminPageEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null || !habbo.hasPermission(BadgeAdmin.PERMISSION)) return;

        String query = this.packet.readString();
        String filter = this.packet.readString();
        int page = this.packet.readInt();

        this.client.sendResponse(new BadgeAdminPageComposer(BadgeAdmin.page(query, filter, page), BadgeAdmin.uploadEnabled()));
    }
}
