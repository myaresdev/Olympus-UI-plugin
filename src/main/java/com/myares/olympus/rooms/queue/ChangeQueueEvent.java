package com.myares.olympus.rooms.queue;

import com.eu.habbo.messages.incoming.MessageHandler;

/**
 * Official {@code ChangeQueue} (3093, {@code int targetQueue}). No emulator handles it; here any target
 * means "stop waiting": the visitor leaves the list and is sent back to the hotel view.
 */
public class ChangeQueueEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        this.packet.readInt();

        RoomQueue.leave(this.client.getHabbo(), true);
    }
}
