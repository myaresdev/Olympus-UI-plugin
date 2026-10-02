package com.myares.olympus.profile;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Header 2506: a leading boolean the official client always sends as false, then chat mode, bubble
 * width and scroll speed. Arcturus 3.5.5 has no handler for it.
 */
public class SaveChatPreferencesEvent extends MessageHandler {
    public static final int HEADER = 2506;

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        this.packet.readBoolean();
        int chatMode = this.packet.readInt();
        int chatBubbleWidth = this.packet.readInt();
        int chatScrollSpeed = this.packet.readInt();

        ProfilePrefs.saveChatPreferences(habbo.getHabboInfo().getId(), chatMode, chatBubbleWidth, chatScrollSpeed);
    }
}
