package com.myares.olympus.wired;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Runtime furni variables (@opacity, @gravity, @wallitem_offset) only exist in Polaris' wired
 * engine. Answering "unsupported" makes the Inspection tab fall back to its local values
 * instead of waiting for a reply.
 */
public class WiredFurniRuntimeStateRequestEvent extends MessageHandler {
    public static final int WIRED_FURNI_RUNTIME_STATE_REQUEST = 10028;
    public static final int WIRED_FURNI_RUNTIME_STATE = 5108;

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        Room room = habbo.getHabboInfo().getCurrentRoom();
        if (room == null || this.packet.bytesAvailable() < 8) return;

        int itemId = this.packet.readInt();
        this.packet.readInt(); // action
        String key = this.packet.readString();

        ServerMessage message = new ServerMessage(WIRED_FURNI_RUNTIME_STATE);
        message.appendInt(itemId);
        message.appendString(key != null ? key : "");
        message.appendInt(0);
        message.appendBoolean(false); // supported
        message.appendBoolean(false); // success
        this.client.sendResponse(message);
    }
}
