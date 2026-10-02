package com.myares.olympus.rooms.queue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Per-room waiting lists, independent from the emulator so the ordering rules can be tested.
 * Club members form a priority lane that is served before the normal one, as the official
 * {@code RoomQueueStatus} (2208) models with its {@code c} / {@code d} queue types.
 */
public final class RoomQueueState {
    public static final class Entry {
        public final int userId;
        public final boolean club;
        public final String password;

        Entry(int userId, boolean club, String password) {
            this.userId = userId;
            this.club = club;
            this.password = password == null ? "" : password;
        }
    }

    /** Users of the same lane ahead of the asker, the asker included; {@code club} is the full lane for a normal user. */
    public static final class Ahead {
        public final int club;
        public final int normal;

        Ahead(int club, int normal) {
            this.club = club;
            this.normal = normal;
        }

        public int position() {
            return this.club + this.normal;
        }
    }

    private final Map<Integer, List<Entry>> queues = new HashMap<>();

    /** Adds the user to the room's list; a user already waiting for that room keeps the place, waiting elsewhere is dropped. */
    public synchronized Ahead enqueue(int roomId, int userId, boolean club, String password) {
        List<Entry> queue = this.queues.get(roomId);
        if (queue == null || indexOf(queue, userId) < 0) {
            this.remove(userId);
            queue = this.queues.computeIfAbsent(roomId, key -> new ArrayList<>());
            queue.add(new Entry(userId, club, password));
        }
        return this.ahead(roomId, userId);
    }

    /** Returns the room the user was waiting for, or {@code null}. */
    public synchronized Integer remove(int userId) {
        Iterator<Map.Entry<Integer, List<Entry>>> rooms = this.queues.entrySet().iterator();
        while (rooms.hasNext()) {
            Map.Entry<Integer, List<Entry>> room = rooms.next();
            int index = indexOf(room.getValue(), userId);
            if (index < 0) continue;
            room.getValue().remove(index);
            if (room.getValue().isEmpty()) rooms.remove();
            return room.getKey();
        }
        return null;
    }

    /** Pops the next user to admit: the oldest club member, otherwise the oldest normal user. */
    public synchronized Entry pollNext(int roomId) {
        List<Entry> queue = this.queues.get(roomId);
        if (queue == null || queue.isEmpty()) return null;

        int index = 0;
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).club) {
                index = i;
                break;
            }
        }
        Entry next = queue.remove(index);
        if (queue.isEmpty()) this.queues.remove(roomId);
        return next;
    }

    public synchronized Ahead ahead(int roomId, int userId) {
        List<Entry> queue = this.queues.get(roomId);
        if (queue == null) return null;
        int index = indexOf(queue, userId);
        if (index < 0) return null;

        boolean club = queue.get(index).club;
        int clubAhead = 0;
        int normalAhead = 0;
        for (int i = 0; i < queue.size(); i++) {
            Entry entry = queue.get(i);
            if (entry.club) {
                if (club ? i <= index : true) clubAhead++;
            } else if (!club && i <= index) {
                normalAhead++;
            }
        }
        return new Ahead(clubAhead, normalAhead);
    }

    public synchronized List<Integer> users(int roomId) {
        List<Integer> users = new ArrayList<>();
        List<Entry> queue = this.queues.get(roomId);
        if (queue != null) for (Entry entry : queue) users.add(entry.userId);
        return users;
    }

    public synchronized int size(int roomId) {
        List<Entry> queue = this.queues.get(roomId);
        return queue == null ? 0 : queue.size();
    }

    private static int indexOf(List<Entry> queue, int userId) {
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).userId == userId) return i;
        }
        return -1;
    }
}
