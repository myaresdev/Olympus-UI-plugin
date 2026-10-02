package com.myares.olympus.wired;

import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

public class WiredMonitorDataComposer extends MessageComposer {
    private final Room room;

    public WiredMonitorDataComposer(Room room) {
        this.room = room;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(WiredMonitor.WIRED_MONITOR_DATA);

        WiredMonitor.RoomLoad load = WiredMonitor.load(this.room);
        int cap = WiredMonitor.capPerWindow();
        long now = System.currentTimeMillis();

        this.response.appendInt(load.usage(now, cap));
        this.response.appendInt(cap);
        this.response.appendBoolean(load.isHeavy(now, cap));
        this.response.appendInt(0); // delayed events pending: Arcturus has no delayed queue to inspect
        this.response.appendInt(0); // delayed events limit
        this.response.appendInt(0); // average execution ms: not measurable from a plugin
        this.response.appendInt(0); // peak execution ms
        this.response.appendInt(0); // recursion depth current
        this.response.appendInt(0); // recursion depth limit
        this.response.appendInt(0); // killed remaining seconds
        this.response.appendInt(WiredMonitor.WINDOW_MS);
        this.response.appendInt(0); // overload average threshold ms
        this.response.appendInt(0); // overload peak threshold ms
        this.response.appendInt(WiredMonitor.HEAVY_USAGE_PERCENT);
        this.response.appendInt(WiredMonitor.HEAVY_CONSECUTIVE_WINDOWS);
        this.response.appendInt(0); // overload consecutive windows threshold
        this.response.appendInt(0); // heavy delayed threshold percent

        List<WiredMonitor.LogSummary> summaries = load.summaries();
        this.response.appendInt(summaries.size());
        for (WiredMonitor.LogSummary summary : summaries) {
            this.response.appendString(summary.type);
            this.response.appendString(summary.severity);
            this.response.appendInt(summary.amount);
            this.response.appendInt(summary.latest.occurredAtSeconds);
            this.response.appendString(summary.latest.reason);
            this.response.appendString(summary.latest.sourceLabel);
            this.response.appendInt(summary.latest.sourceId);
        }

        List<WiredMonitor.LogEntry> history = load.history();
        this.response.appendInt(history.size());
        for (WiredMonitor.LogEntry entry : history) {
            this.response.appendString(entry.type);
            this.response.appendString(entry.severity);
            this.response.appendInt(entry.occurredAtSeconds);
            this.response.appendString(entry.reason);
            this.response.appendString(entry.sourceLabel);
            this.response.appendInt(entry.sourceId);
        }

        return this.response;
    }
}
