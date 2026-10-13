package com.myares.olympus.badges;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.HabboBadge;
import com.eu.habbo.habbohotel.users.inventory.BadgesComponent;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.users.UserBadgesComposer;

import java.util.ArrayList;

/**
 * Stock UserWearBadgeEvent reads exactly 5 (slot, code) pairs. The Olympus-UI client
 * sends one pair per slot it shows (user.badges.max.slots), so the count comes
 * from hotel.badges.max.slots and stops when the packet runs out.
 */
public class UserWearBadgeSlotsEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        BadgesComponent.resetSlots(this.client.getHabbo());

        ArrayList<HabboBadge> updatedBadges = new ArrayList<>();
        ArrayList<Integer> usedSlots = new ArrayList<>();
        int maxSlots = Emulator.getConfig().getInt("hotel.badges.max.slots", 5);

        for (int i = 0; i < maxSlots && this.packet.bytesAvailable() > 0; i++) {
            int slot = this.packet.readInt();

            if (slot < 1 || slot > maxSlots)
                return;

            String badgeId = this.packet.readString();

            if (badgeId.isEmpty())
                continue;

            HabboBadge badge = this.client.getHabbo().getInventory().getBadgesComponent().getBadge(badgeId);

            if (badge != null && !updatedBadges.contains(badge) && !usedSlots.contains(slot)) {
                usedSlots.add(slot);
                badge.setSlot(slot);
                badge.needsUpdate(true);
                Emulator.getThreading().run(badge);
                updatedBadges.add(badge);
            }
        }

        if (this.client.getHabbo().getHabboInfo().getCurrentRoom() != null) {
            this.client.getHabbo().getHabboInfo().getCurrentRoom().sendComposer(new UserBadgesComposer(updatedBadges, this.client.getHabbo().getHabboInfo().getId()).compose());
        } else {
            this.client.sendResponse(new UserBadgesComposer(updatedBadges, this.client.getHabbo().getHabboInfo().getId()));
        }
    }
}
