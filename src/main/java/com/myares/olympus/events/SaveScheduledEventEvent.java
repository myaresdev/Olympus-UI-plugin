package com.myares.olympus.events;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class SaveScheduledEventEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        if (!EventsSchedule.canManage(habbo)) return;

        int from = this.packet.readInt();
        int startsAt = this.packet.readInt();

        if (EventsSchedule.save(habbo, startsAt, this.packet.readString())) EventsSchedule.broadcastUpcoming();

        EventsSchedule.sendSchedule(this.client, from);
    }
}
