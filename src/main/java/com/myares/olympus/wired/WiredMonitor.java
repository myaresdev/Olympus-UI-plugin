package com.myares.olympus.wired;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.items.interactions.InteractionWiredTrigger;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.wired.WiredTriggerType;
import com.eu.habbo.plugin.events.furniture.wired.WiredStackTriggeredEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-room wired load, fed by WiredStackTriggeredEvent. Arcturus fires that event before the
 * effects run and offers no timing, so only the stack count per second is real: it is also
 * enforced as a cap, which is what stops a runaway loop. Execution times, recursion depth and
 * delayed events are reported as 0 / unmeasured.
 */
public final class WiredMonitor {
    public static final int WIRED_MONITOR_REQUEST = 10021;
    public static final int WIRED_MONITOR_DATA = 5101;

    static final int WINDOW_MS = 1000;
    static final int HEAVY_USAGE_PERCENT = 80;
    static final int HEAVY_CONSECUTIVE_WINDOWS = 3;
    static final int HISTORY_LIMIT = 100;
    static final String EXECUTION_CAP = "EXECUTION_CAP";
    static final String SEVERITY_WARNING = "WARNING";

    private static final Map<Integer, RoomLoad> ROOMS = new ConcurrentHashMap<>();

    private WiredMonitor() {
    }

    public static int capPerWindow() {
        return Math.max(1, Emulator.getConfig().getInt("olympus.wired.cap_per_second", 500));
    }

    /* Returns false when the room is over its cap: the caller cancels the stack. */
    public static boolean onStackTriggered(WiredStackTriggeredEvent event) {
        if (event.room == null) return true;

        return load(event.room).record(System.currentTimeMillis(), event.trigger, capPerWindow());
    }

    public static RoomLoad load(Room room) {
        return ROOMS.computeIfAbsent(room.getId(), id -> new RoomLoad());
    }

    public static void forget(Room room) {
        if (room != null) ROOMS.remove(room.getId());
    }

    /* Read-only: a room that never ran wired gets no entry from being listed. */
    public static int usage(Room room, long now, int cap) {
        RoomLoad load = ROOMS.get(room.getId());

        return load != null ? load.usage(now, cap) : 0;
    }

    public static boolean isHeavy(Room room, long now, int cap) {
        RoomLoad load = ROOMS.get(room.getId());

        return load != null && load.isHeavy(now, cap);
    }

    public static final class LogEntry {
        final String type;
        final String severity;
        final int occurredAtSeconds;
        final String reason;
        final String sourceLabel;
        final int sourceId;

        LogEntry(String type, String severity, int occurredAtSeconds, String reason, String sourceLabel, int sourceId) {
            this.type = type;
            this.severity = severity;
            this.occurredAtSeconds = occurredAtSeconds;
            this.reason = reason;
            this.sourceLabel = sourceLabel;
            this.sourceId = sourceId;
        }
    }

    public static final class LogSummary {
        final String type;
        final String severity;
        final int amount;
        final LogEntry latest;

        LogSummary(String type, String severity, int amount, LogEntry latest) {
            this.type = type;
            this.severity = severity;
            this.amount = amount;
            this.latest = latest;
        }
    }

    public static final class RoomLoad {
        private long windowStart;
        private int windowCount;
        private int lastWindowCount;
        private int heavyWindows;
        private boolean heavy;
        private final Deque<LogEntry> history = new ArrayDeque<>();

        synchronized boolean record(long now, InteractionWiredTrigger trigger, int cap) {
            roll(now, cap);
            this.windowCount++;

            if (this.windowCount <= cap) return true;

            this.history.addLast(new LogEntry(EXECUTION_CAP, SEVERITY_WARNING, (int) (now / 1000),
                    "Più di " + cap + " stack wired in un secondo: l'esecuzione è stata saltata.",
                    triggerLabel(trigger), trigger != null ? trigger.getId() : 0));
            if (this.history.size() > HISTORY_LIMIT) this.history.removeFirst();

            return false;
        }

        /* Usage shown is the last full window plus the running one, so a quiet room reads 0 within a second. */
        synchronized int usage(long now, int cap) {
            roll(now, cap);
            return Math.max(this.windowCount, this.lastWindowCount);
        }

        synchronized boolean isHeavy(long now, int cap) {
            roll(now, cap);
            return this.heavy;
        }

        synchronized List<LogEntry> history() {
            return new ArrayList<>(this.history);
        }

        synchronized List<LogSummary> summaries() {
            Map<String, int[]> counts = new LinkedHashMap<>();
            Map<String, LogEntry> latest = new LinkedHashMap<>();

            for (LogEntry entry : this.history) {
                counts.computeIfAbsent(entry.type, k -> new int[1])[0]++;
                latest.put(entry.type, entry);
            }

            List<LogSummary> result = new ArrayList<>(counts.size());
            for (Map.Entry<String, int[]> entry : counts.entrySet()) {
                LogEntry last = latest.get(entry.getKey());
                result.add(new LogSummary(entry.getKey(), last.severity, entry.getValue()[0], last));
            }
            return result;
        }

        synchronized void clearLogs() {
            this.history.clear();
        }

        private void roll(long now, int cap) {
            if (now - this.windowStart < WINDOW_MS) return;

            long elapsedWindows = (now - this.windowStart) / WINDOW_MS;
            boolean lastWasHeavy = this.windowCount * 100L >= (long) cap * HEAVY_USAGE_PERCENT;

            this.heavyWindows = (lastWasHeavy && elapsedWindows == 1) ? this.heavyWindows + 1 : 0;
            this.heavy = this.heavyWindows >= HEAVY_CONSECUTIVE_WINDOWS;
            this.lastWindowCount = elapsedWindows == 1 ? this.windowCount : 0;
            this.windowCount = 0;
            this.windowStart = now - ((now - this.windowStart) % WINDOW_MS);
        }

        private static String triggerLabel(InteractionWiredTrigger trigger) {
            if (trigger == null) return "wired";

            WiredTriggerType type = trigger.getType();
            String base = trigger.getBaseItem() != null ? trigger.getBaseItem().getName() : null;

            return base != null ? base : (type != null ? type.name() : "wired");
        }
    }
}
