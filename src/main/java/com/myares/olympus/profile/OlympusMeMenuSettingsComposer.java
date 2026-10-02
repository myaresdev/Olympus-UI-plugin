package com.myares.olympus.profile;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.eu.habbo.messages.outgoing.Outgoing;

/**
 * Arcturus' MeMenuSettingsComposer stops at the chat colour; the client reads the privacy flags, the
 * soundboard volume, the chat preferences and the profile visibility as optional trailing fields, in
 * this order. Chat preferences are the official defaults until a handler stores them.
 */
public class OlympusMeMenuSettingsComposer extends MessageComposer {
    private final Habbo habbo;

    public OlympusMeMenuSettingsComposer(Habbo habbo) {
        this.habbo = habbo;
    }

    @Override
    protected ServerMessage composeInternal() {
        ProfilePrefs.Prefs prefs = ProfilePrefs.of(this.habbo.getHabboInfo().getId());

        this.response.init(Outgoing.MeMenuSettingsComposer);
        this.response.appendInt(this.habbo.getHabboStats().volumeSystem);
        this.response.appendInt(this.habbo.getHabboStats().volumeFurni);
        this.response.appendInt(this.habbo.getHabboStats().volumeTrax);
        this.response.appendBoolean(this.habbo.getHabboStats().preferOldChat);
        this.response.appendBoolean(this.habbo.getHabboStats().blockRoomInvites);
        this.response.appendBoolean(this.habbo.getHabboStats().blockCameraFollow);
        this.response.appendInt(this.habbo.getHabboStats().uiFlags);
        this.response.appendInt(this.habbo.getHabboStats().chatColor.getType());

        this.response.appendBoolean(!prefs.hideOnline);
        this.response.appendBoolean(!this.habbo.getHabboStats().blockFollowing);
        this.response.appendBoolean(!this.habbo.getHabboStats().blockFriendRequests);
        this.response.appendInt(prefs.volumeSoundboard);

        this.response.appendBoolean(false); // wired whisper disabled
        this.response.appendInt(0); // chat mode: free flow
        this.response.appendInt(1); // chat bubble width: normal
        this.response.appendInt(1); // chat scroll speed: normal
        this.response.appendInt(0); // online indicator: everyone
        this.response.appendBoolean(!prefs.hideProfile);

        return this.response;
    }
}
