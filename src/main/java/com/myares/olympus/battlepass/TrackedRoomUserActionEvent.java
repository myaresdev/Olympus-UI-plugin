package com.myares.olympus.battlepass;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.Incoming;
import com.eu.habbo.messages.incoming.rooms.users.RoomUserActionEvent;
import io.netty.buffer.ByteBuf;

/**
 * The emulator's gesture handler, unchanged, plus one count for the wave task.
 * UserIdleEvent fires for every gesture without saying which one, so the action id
 * is read ahead from the packet before the emulator consumes it.
 */
public class TrackedRoomUserActionEvent extends RoomUserActionEvent {
    public static final int HEADER = Incoming.RoomUserActionEvent;

    private static final int ACTION_WAVE = 1;

    @Override
    public void handle() throws Exception {
        ByteBuf buffer = this.packet.getBuffer();
        int action = buffer.readableBytes() >= 4 ? buffer.getInt(buffer.readerIndex()) : -1;

        super.handle();

        Habbo habbo = this.client.getHabbo();

        if (action == ACTION_WAVE && habbo != null && habbo.getHabboInfo().getCurrentRoom() != null) {
            BattlePassManager.get().trackTask(habbo, BattlePassTask.WAVE, 1);
        }
    }
}
