package com.myares.olympus.badges;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.myares.olympus.custombadges.CustomBadgeException;

/** badgeCode, rarity ("" goes back to the owner count). */
public class SetBadgeRarityEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null || !habbo.hasPermission(BadgeAdmin.PERMISSION)) return;

        String badgeCode = this.packet.readString();
        String rarity = this.packet.readString();

        try {
            String saved = BadgeAdmin.setRarity(habbo.getHabboInfo().getId(), badgeCode, rarity);
            this.client.sendResponse(BadgeAdminResultComposer.done(BadgeAdmin.ACTION_RARITY, badgeCode.trim(), saved));
        } catch (CustomBadgeException e) {
            this.client.sendResponse(BadgeAdminResultComposer.failed(BadgeAdmin.ACTION_RARITY, badgeCode, e));
        }
    }
}
