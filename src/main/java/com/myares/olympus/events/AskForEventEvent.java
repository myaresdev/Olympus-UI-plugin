package com.myares.olympus.events;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

public class AskForEventEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        int from = this.packet.readInt();
        int now = Emulator.getIntUnixTimestamp();

        /* Asking for an event is pointless while one is running. */
        if (EventsSchedule.liveOf(EventsSchedule.upcoming(now), now) == null) EventsSchedule.ask(habbo.getHabboInfo().getId(), now);

        EventsSchedule.sendSchedule(this.client, from);
    }
}
