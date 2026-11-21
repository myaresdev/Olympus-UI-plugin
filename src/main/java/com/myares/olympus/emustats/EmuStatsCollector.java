package com.myares.olympus.emustats;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.GameEnvironment;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboInfo;
import com.myares.olympus.wired.WiredMonitor;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;

final class EmuStatsCollector {
    private static final long MB = 1024L * 1024L;
    private static final EmuStats.MemoryHistory MEMORY_HISTORY = new EmuStats.MemoryHistory();

    private static int peakPlayers;
    private static int peakSessions;
    private static long previousGcCollections = -1;
    private static long previousGcTimeMs;

    private EmuStatsCollector() {
    }

    static synchronized EmuStats.Snapshot collect() {
        long now = System.currentTimeMillis();
        EmuStats.Snapshot snapshot = new EmuStats.Snapshot();

        snapshot.serverTimeSeconds = Emulator.getIntUnixTimestamp();
        snapshot.uptimeSeconds = Emulator.getOnlineTime();

        Runtime runtime = Runtime.getRuntime();
        snapshot.memoryUsedMb = (int) ((runtime.totalMemory() - runtime.freeMemory()) / MB);
        snapshot.memoryMaxMb = (int) (runtime.maxMemory() / MB);
        snapshot.memoryAllocatedMb = (int) (runtime.totalMemory() / MB);
        snapshot.memoryHistory = MEMORY_HISTORY.record(now, snapshot.memoryUsedMb, snapshot.memoryMaxMb);

        OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
        if (os instanceof com.sun.management.OperatingSystemMXBean) {
            double load = ((com.sun.management.OperatingSystemMXBean) os).getProcessCpuLoad();
            snapshot.cpuLoadPermille = (int) Math.round(Math.max(0D, load) * 1000D);
        }
        snapshot.threads = ManagementFactory.getThreadMXBean().getThreadCount();

        List<Room> rooms = new ArrayList<>();
        GameEnvironment environment = Emulator.getGameEnvironment();
        if (environment != null) {
            if (environment.getHabboManager() != null) collectUsers(snapshot, environment.getHabboManager().getOnlineHabbos().values());
            if (environment.getRoomManager() != null) rooms = environment.getRoomManager().getActiveRooms();
        }
        collectRooms(snapshot, rooms, now);

        if (Emulator.getGameServer() != null && Emulator.getGameServer().getGameClientManager() != null) {
            snapshot.sessions = Emulator.getGameServer().getGameClientManager().getSessions().size();
        }

        peakPlayers = Math.max(peakPlayers, snapshot.players);
        peakSessions = Math.max(peakSessions, snapshot.sessions);
        snapshot.peakPlayers = peakPlayers;
        snapshot.peakSessions = peakSessions;

        collectPool(snapshot);
        collectScheduler(snapshot);
        collectGc(snapshot);

        return snapshot;
    }

    private static void collectUsers(EmuStats.Snapshot snapshot, Iterable<Habbo> habbos) {
        for (Habbo habbo : habbos) {
            HabboInfo info = habbo != null ? habbo.getHabboInfo() : null;
            if (info == null) continue;

            snapshot.players++;
            if (snapshot.users.size() >= EmuStats.USERS_LIMIT) continue;

            Room room = info.getCurrentRoom();
            snapshot.users.add(new EmuStats.UserRow(info.getId(), text(info.getUsername()),
                    info.getRank() != null ? text(info.getRank().getName()) : "", info.getCredits(),
                    room != null ? room.getId() : 0));
        }

        Collections.sort(snapshot.users, new Comparator<EmuStats.UserRow>() {
            @Override
            public int compare(EmuStats.UserRow a, EmuStats.UserRow b) {
                return a.username.compareToIgnoreCase(b.username);
            }
        });
    }

    private static void collectRooms(EmuStats.Snapshot snapshot, List<Room> rooms, long now) {
        int cap = WiredMonitor.capPerWindow();
        snapshot.wiredCapPerSecond = cap;

        for (Room room : rooms) {
            if (room == null) continue;

            snapshot.loadedRooms++;
            snapshot.rooms.add(new EmuStats.RoomRow(room.getId(), text(room.getName()), room.getUserCount(), room.itemCount()));

            int stacks = WiredMonitor.usage(room, now, cap);
            if (stacks > 0) snapshot.wired.add(new EmuStats.WiredRow(room.getId(), text(room.getName()), stacks, WiredMonitor.isHeavy(room, now, cap)));
        }

        Collections.sort(snapshot.rooms, new Comparator<EmuStats.RoomRow>() {
            @Override
            public int compare(EmuStats.RoomRow a, EmuStats.RoomRow b) {
                return a.players != b.players ? Integer.compare(b.players, a.players) : Integer.compare(b.items, a.items);
            }
        });
        Collections.sort(snapshot.wired, new Comparator<EmuStats.WiredRow>() {
            @Override
            public int compare(EmuStats.WiredRow a, EmuStats.WiredRow b) {
                return Integer.compare(b.stacksPerSecond, a.stacksPerSecond);
            }
        });

        snapshot.rooms = limit(snapshot.rooms, EmuStats.ROOMS_LIMIT);
        snapshot.wired = limit(snapshot.wired, EmuStats.WIRED_LIMIT);
    }

    private static void collectPool(EmuStats.Snapshot snapshot) {
        HikariDataSource dataSource = Emulator.getDatabase() != null ? Emulator.getDatabase().getDataSource() : null;
        if (dataSource == null) return;

        snapshot.poolMax = dataSource.getMaximumPoolSize();

        HikariPoolMXBean pool = dataSource.getHikariPoolMXBean();
        if (pool == null) return;

        snapshot.poolActive = pool.getActiveConnections();
        snapshot.poolIdle = pool.getIdleConnections();
        snapshot.poolTotal = pool.getTotalConnections();
        snapshot.poolWaiting = pool.getThreadsAwaitingConnection();
    }

    private static void collectScheduler(EmuStats.Snapshot snapshot) {
        ExecutorService service = Emulator.getThreading() != null ? Emulator.getThreading().getService() : null;
        if (service == null) return;

        snapshot.schedulerRunning = !service.isShutdown();
        if (!(service instanceof ScheduledThreadPoolExecutor)) return;

        ScheduledThreadPoolExecutor executor = (ScheduledThreadPoolExecutor) service;
        snapshot.schedulerQueued = executor.getQueue().size();
        snapshot.schedulerActive = executor.getActiveCount();
        snapshot.schedulerPoolSize = executor.getPoolSize();
        snapshot.schedulerCompleted = clamp(executor.getCompletedTaskCount());
    }

    /* The deltas are per request: with one window open they cover its 2.5 s refresh. */
    private static void collectGc(EmuStats.Snapshot snapshot) {
        long collections = 0;
        long timeMs = 0;

        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (gc.getCollectionCount() > 0) collections += gc.getCollectionCount();
            if (gc.getCollectionTime() > 0) timeMs += gc.getCollectionTime();
        }

        snapshot.gcCollections = clamp(collections);
        snapshot.gcTimeMs = clamp(timeMs);
        if (previousGcCollections >= 0) {
            snapshot.gcCollectionsSinceLastSample = clamp(Math.max(0, collections - previousGcCollections));
            snapshot.gcTimeSinceLastSampleMs = clamp(Math.max(0, timeMs - previousGcTimeMs));
        }

        previousGcCollections = collections;
        previousGcTimeMs = timeMs;
    }

    private static <T> List<T> limit(List<T> rows, int limit) {
        return rows.size() > limit ? new ArrayList<>(rows.subList(0, limit)) : rows;
    }

    private static int clamp(long value) {
        return (int) Math.min(Integer.MAX_VALUE, value);
    }

    private static String text(String value) {
        return value != null ? value : "";
    }
}
