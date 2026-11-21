package com.myares.olympus.emustats;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Emulator statistics for the staff window of the client, one snapshot per request over the
 * game socket. Only what Arcturus can measure is sent: it times neither wired stacks nor room
 * cycles and counts no packets, so the client shows those figures as zero.
 */
public final class EmuStats {
    public static final int REQUEST = 9470;
    public static final int DATA = 9470;

    static final String PERMISSION = "acc_modtool_room_info";
    static final int USERS_LIMIT = 500;
    static final int ROOMS_LIMIT = 200;
    static final int WIRED_LIMIT = 50;

    private EmuStats() {
    }

    static final class Snapshot {
        int serverTimeSeconds;
        int uptimeSeconds;
        int memoryUsedMb;
        int memoryMaxMb;
        int memoryAllocatedMb;
        int cpuLoadPermille;
        int threads;
        int players;
        int peakPlayers;
        int loadedRooms;
        int sessions;
        int peakSessions;

        int poolActive;
        int poolIdle;
        int poolTotal;
        int poolWaiting;
        int poolMax;

        int schedulerQueued;
        int schedulerActive;
        int schedulerPoolSize;
        int schedulerCompleted;
        boolean schedulerRunning;

        int gcCollections;
        int gcTimeMs;
        int gcCollectionsSinceLastSample;
        int gcTimeSinceLastSampleMs;

        List<MemoryPoint> memoryHistory = new ArrayList<>();
        List<UserRow> users = new ArrayList<>();
        List<RoomRow> rooms = new ArrayList<>();
        int wiredCapPerSecond;
        List<WiredRow> wired = new ArrayList<>();
    }

    static final class MemoryPoint {
        final int timestampSeconds;
        final int usedMb;
        final int maxMb;

        MemoryPoint(int timestampSeconds, int usedMb, int maxMb) {
            this.timestampSeconds = timestampSeconds;
            this.usedMb = usedMb;
            this.maxMb = maxMb;
        }
    }

    static final class UserRow {
        final int id;
        final String username;
        final String rank;
        final int credits;
        final int roomId;

        UserRow(int id, String username, String rank, int credits, int roomId) {
            this.id = id;
            this.username = username;
            this.rank = rank;
            this.credits = credits;
            this.roomId = roomId;
        }
    }

    static final class RoomRow {
        final int roomId;
        final String name;
        final int players;
        final int items;

        RoomRow(int roomId, String name, int players, int items) {
            this.roomId = roomId;
            this.name = name;
            this.players = players;
            this.items = items;
        }
    }

    static final class WiredRow {
        final int roomId;
        final String name;
        final int stacksPerSecond;
        final boolean heavy;

        WiredRow(int roomId, String name, int stacksPerSecond, boolean heavy) {
            this.roomId = roomId;
            this.name = name;
            this.stacksPerSecond = stacksPerSecond;
            this.heavy = heavy;
        }
    }

    /* Nothing samples while the window is closed: the chart covers the time it has been open. */
    static final class MemoryHistory {
        static final int LIMIT = 90;
        static final long MIN_SPACING_MS = 2000;

        private final Deque<MemoryPoint> points = new ArrayDeque<>();
        private long lastRecordedMs;

        synchronized List<MemoryPoint> record(long nowMs, int usedMb, int maxMb) {
            if (this.points.isEmpty() || nowMs - this.lastRecordedMs >= MIN_SPACING_MS) {
                this.points.addLast(new MemoryPoint((int) (nowMs / 1000), usedMb, maxMb));
                this.lastRecordedMs = nowMs;

                if (this.points.size() > LIMIT) this.points.removeFirst();
            }

            return new ArrayList<>(this.points);
        }
    }
}
