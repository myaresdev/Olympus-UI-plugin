package com.myares.olympus.events;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/* The server clock comes first: the client finds the live event by itself as the hours pass. */
public class UpcomingEventsComposer extends MessageComposer {
    private final int now;
    private final List<EventsSchedule.Entry> entries;

    public UpcomingEventsComposer(int now, List<EventsSchedule.Entry> entries) {
        this.now = now;
        this.entries = entries;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(EventsSchedule.UPCOMING);
        this.response.appendInt(this.now);
        EventsScheduleComposer.writeEntries(this.response, this.entries);

        return this.response;
    }
}
