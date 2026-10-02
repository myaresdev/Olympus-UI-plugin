package com.myares.olympus.friends;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Header 4085 (Nitro MARK_CONSOLE_READ): the client has the conversation with a
 * friend open and read. The peer gets CONSOLE_READ_RECEIPT so his own messages
 * turn to the read ticks; the emulator keeps no read state per message.
 */
public class MarkConsoleReadEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();

        if (habbo == null) return;

        int peerId = this.packet.readInt();

        if (peerId <= 0 || habbo.getMessenger().getFriend(peerId) == null) return;

        Habbo peer = Emulator.getGameEnvironment().getHabboManager().getHabbo(peerId);

        if (peer == null || peer.getClient() == null) return;

        peer.getClient().sendResponse(new ConsoleReadReceiptComposer(habbo.getHabboInfo().getId()));
    }
}
