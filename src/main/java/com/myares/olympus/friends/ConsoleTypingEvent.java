package com.myares.olympus.friends;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Header 4087 (Nitro CONSOLE_TYPING): the client says whether it is typing to a
 * friend. Relayed as FRIEND_TYPING to the peer when he is online; nothing is
 * stored. Only friends can be notified, so a crafted packet cannot poke strangers.
 */
public class ConsoleTypingEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (habbo == null) return;

        int peerId = this.packet.readInt();
        boolean typing = this.packet.readBoolean();

        if (peerId <= 0 || habbo.getMessenger().getFriend(peerId) == null) return;

        Habbo peer = Emulator.getGameEnvironment().getHabboManager().getHabbo(peerId);

        if (peer == null || peer.getClient() == null) return;

        peer.getClient().sendResponse(new FriendTypingComposer(habbo.getHabboInfo().getId(), typing));
    }
}
