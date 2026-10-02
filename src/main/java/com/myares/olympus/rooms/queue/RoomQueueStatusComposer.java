package com.myares.olympus.rooms.queue;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.eu.habbo.messages.outgoing.Outgoing;

/**
 * Official {@code RoomQueueStatus} (2208) with one "visitors" set (target 2): the {@code c} size is
 * the club lane ahead of the receiver, the {@code d} size the normal lane, so the client position is
 * their sum. The emulator ships a hardcoded stub for this header; this is the real one.
 */
public class RoomQueueStatusComposer extends MessageComposer {
    public static final int TARGET_VISITOR = 2;

    private final int roomId;
    private final RoomQueueState.Ahead ahead;

    public RoomQueueStatusComposer(int roomId, RoomQueueState.Ahead ahead) {
        this.roomId = roomId;
        this.ahead = ahead;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.RoomQueueStatusMessage);
        this.response.appendInt(this.roomId);
        this.response.appendInt(1);
        this.response.appendString("visitors");
        this.response.appendInt(TARGET_VISITOR);
        this.response.appendInt(2);
        this.response.appendString("c");
        this.response.appendInt(this.ahead.club);
        this.response.appendString("d");
        this.response.appendInt(this.ahead.normal);
        return this.response;
    }
}
