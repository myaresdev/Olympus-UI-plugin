package com.myares.olympus.emustats;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class EmuStatsDataComposer extends MessageComposer {
    private final EmuStats.Snapshot snapshot;

    /* A null snapshot tells the client it is not allowed to see the statistics. */
    public EmuStatsDataComposer(EmuStats.Snapshot snapshot) {
        this.snapshot = snapshot;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(EmuStats.DATA);
        write(this.response, this.snapshot);

        return this.response;
    }

    static void write(ServerMessage message, EmuStats.Snapshot snapshot) {
        message.appendBoolean(snapshot != null);
        if (snapshot == null) return;

        message.appendInt(snapshot.serverTimeSeconds);
        message.appendInt(snapshot.uptimeSeconds);
        message.appendInt(snapshot.memoryUsedMb);
        message.appendInt(snapshot.memoryMaxMb);
        message.appendInt(snapshot.memoryAllocatedMb);
        message.appendInt(snapshot.cpuLoadPermille);
        message.appendInt(snapshot.threads);
        message.appendInt(snapshot.players);
        message.appendInt(snapshot.peakPlayers);
        message.appendInt(snapshot.loadedRooms);
        message.appendInt(snapshot.sessions);
        message.appendInt(snapshot.peakSessions);

        message.appendInt(snapshot.poolActive);
        message.appendInt(snapshot.poolIdle);
        message.appendInt(snapshot.poolTotal);
        message.appendInt(snapshot.poolWaiting);
        message.appendInt(snapshot.poolMax);

        message.appendInt(snapshot.schedulerQueued);
        message.appendInt(snapshot.schedulerActive);
        message.appendInt(snapshot.schedulerPoolSize);
        message.appendInt(snapshot.schedulerCompleted);
        message.appendBoolean(snapshot.schedulerRunning);

        message.appendInt(snapshot.gcCollections);
        message.appendInt(snapshot.gcTimeMs);
        message.appendInt(snapshot.gcCollectionsSinceLastSample);
        message.appendInt(snapshot.gcTimeSinceLastSampleMs);

        message.appendInt(snapshot.memoryHistory.size());
        for (EmuStats.MemoryPoint point : snapshot.memoryHistory) {
            message.appendInt(point.timestampSeconds);
            message.appendInt(point.usedMb);
            message.appendInt(point.maxMb);
        }

        message.appendInt(snapshot.users.size());
        for (EmuStats.UserRow user : snapshot.users) {
            message.appendInt(user.id);
            message.appendString(user.username);
            message.appendString(user.rank);
            message.appendInt(user.credits);
            message.appendInt(user.roomId);
        }

        message.appendInt(snapshot.rooms.size());
        for (EmuStats.RoomRow room : snapshot.rooms) {
            message.appendInt(room.roomId);
            message.appendString(room.name);
            message.appendInt(room.players);
            message.appendInt(room.items);
        }

        message.appendInt(snapshot.wiredCapPerSecond);
        message.appendInt(snapshot.wired.size());
        for (EmuStats.WiredRow row : snapshot.wired) {
            message.appendInt(row.roomId);
            message.appendString(row.name);
            message.appendInt(row.stacksPerSecond);
            message.appendBoolean(row.heavy);
        }
    }
}
