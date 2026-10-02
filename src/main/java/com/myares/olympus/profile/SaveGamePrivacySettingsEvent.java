package com.myares.olympus.profile;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Header 9415: online status visible, friends can follow, friend requests allowed, then the optional
 * fourth flag (profile visible to others). Arcturus 3.5.5 has no handler for it, so the client's
 * privacy page was a no-op before this.
 */
public class SaveGamePrivacySettingsEvent extends MessageHandler {
    public static final int HEADER = 9415;

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        boolean hideOnline = !this.packet.readBoolean();
        boolean blockFollowing = !this.packet.readBoolean();
        boolean blockFriendRequests = !this.packet.readBoolean();
        boolean hideProfile = this.packet.bytesAvailable() > 0 ? !this.packet.readBoolean() : ProfilePrefs.of(habbo.getHabboInfo().getId()).hideProfile;

        ProfilePrefs.saveGamePrivacy(habbo, hideOnline, blockFollowing, blockFriendRequests, hideProfile);
    }
}
