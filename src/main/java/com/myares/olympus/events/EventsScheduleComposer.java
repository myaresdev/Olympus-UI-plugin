package com.myares.olympus.events;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

public class EventsScheduleComposer extends MessageComposer {
    private final int from;
    private final boolean canManage;
    private final int requestCount;
    private final boolean hasRequested;
    private final List<EventsSchedule.Entry> entries;

    public EventsScheduleComposer(int from, boolean canManage, int requestCount, boolean hasRequested, List<EventsSchedule.Entry> entries) {
        this.from = from;
        this.canManage = canManage;
        this.requestCount = requestCount;
        this.hasRequested = hasRequested;
        this.entries = entries;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(EventsSchedule.SCHEDULE);
        write(this.response, this.from, this.canManage, this.requestCount, this.hasRequested, this.entries);

        return this.response;
    }

    static void write(ServerMessage message, int from, boolean canManage, int requestCount, boolean hasRequested, List<EventsSchedule.Entry> entries) {
        message.appendInt(from);
        message.appendBoolean(canManage);
        message.appendInt(requestCount);
        message.appendBoolean(hasRequested);
        writeEntries(message, entries);
    }

    static void writeEntries(ServerMessage message, List<EventsSchedule.Entry> entries) {
        message.appendInt(entries.size());

        for (EventsSchedule.Entry entry : entries) {
            message.appendInt(entry.startsAt);
            message.appendString(entry.title);
            message.appendInt(entry.hostId);
            message.appendString(entry.hostName);
            message.appendString(entry.hostFigure);
            message.appendInt(entry.roomId);
        }
    }
}
