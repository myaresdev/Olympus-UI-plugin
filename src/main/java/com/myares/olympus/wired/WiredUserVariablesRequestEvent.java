package com.myares.olympus.wired;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Wired variables are a Polaris feature with no counterpart in Arcturus' wired engine. The
 * client still asks for them when the tools open, so it gets an empty set instead of a timeout:
 * the Inspection tab then shows the built-in @position/@state/@rotation rows only.
 */
public class WiredUserVariablesRequestEvent extends MessageHandler {
    public static final int WIRED_USER_VARIABLES_REQUEST = 10024;
    public static final int WIRED_USER_VARIABLES_DATA = 5103;

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        Room room = habbo.getHabboInfo().getCurrentRoom();
        if (room == null || !WiredAccess.canInspect(room, habbo)) return;

        ServerMessage message = new ServerMessage(WIRED_USER_VARIABLES_DATA);
        message.appendInt(room.getId());
        message.appendInt(0); // user variable definitions
        message.appendInt(0); // users
        message.appendInt(0); // furni variable definitions
        message.appendInt(0); // furnis
        message.appendInt(0); // room variable definitions
        message.appendInt(0); // room assignments
        message.appendInt(0); // context definitions
        this.client.sendResponse(message);
    }
}
