package com.myares.olympus.events;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.gameclients.GameClient;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * The hotel's events calendar: one event per hour slot, scheduled by the staff from the client,
 * and a count of the users asking for an event. The slot of the current hour is the live event.
 */
public final class EventsSchedule {
    private static final Logger LOGGER = LoggerFactory.getLogger(EventsSchedule.class);

    public static final int REQUEST = 9510;
    public static final int SAVE = 9511;
    public static final int DELETE = 9512;
    public static final int ASK = 9513;
    public static final int REQUEST_UPCOMING = 9514;
    public static final int SCHEDULE = 9610;
    public static final int UPCOMING = 9611;

    public static final String TABLE = "olympus_events_schedule";
    public static final String REQUESTS_TABLE = "olympus_events_requests";
    public static final String PERMISSION = "acc_events_schedule";
    /* Not acc_supporttool: hotels give that one to paying ranks too, and they would fill the calendar themselves. */
    private static final String SEED_PERMISSION = "acc_modtool_ticket_q";

    public static final int SLOT = 3600;
    public static final int DAY = 86400;
    public static final int MAX_TITLE = 40;
    public static final int MAX_DAYS_AHEAD = 30;

    public static final class Entry {
        public final int startsAt;
        public final String title;
        public final int hostId;
        public final String hostName;
        public final String hostFigure;
        public final int roomId;

        public Entry(int startsAt, String title, int hostId, String hostName, String hostFigure, int roomId) {
            this.startsAt = startsAt;
            this.title = title;
            this.hostId = hostId;
            this.hostName = hostName == null ? "" : hostName;
            this.hostFigure = hostFigure == null ? "" : hostFigure;
            this.roomId = roomId;
        }
    }

    private EventsSchedule() {
    }

    static int slotStart(int timestamp) {
        return timestamp - Math.floorMod(timestamp, SLOT);
    }

    /* The running hour can still be taken, a slot that ended cannot. */
    static boolean isSchedulable(int startsAt, int now) {
        return startsAt == slotStart(startsAt) && startsAt + SLOT > now && startsAt <= now + MAX_DAYS_AHEAD * DAY;
    }

    static String cleanTitle(String raw) {
        if (raw == null) return "";

        StringBuilder title = new StringBuilder();
        boolean space = false;

        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);

            if (Character.isWhitespace(c) || Character.isISOControl(c)) {
                space = title.length() > 0;
                continue;
            }

            if (space) title.append(' ');
            space = false;
            title.append(c);
        }

        return title.length() > MAX_TITLE ? title.substring(0, MAX_TITLE).trim() : title.toString();
    }

    static Entry liveOf(List<Entry> entries, int now) {
        for (Entry entry : entries) {
            if (entry.startsAt <= now && now < entry.startsAt + SLOT) return entry;
        }

        return null;
    }

    /* Requests start over when an event begins, and a request nobody answered expires after a day. */
    static int requestsSince(int lastEventStart, int now) {
        return Math.max(lastEventStart, now - DAY);
    }

    public static boolean canManage(Habbo habbo) {
        return habbo != null && habbo.hasPermission(PERMISSION);
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + TABLE + "` ("
                        + "`starts_at` INT NOT NULL, "
                        + "`title` VARCHAR(64) NOT NULL, "
                        + "`host_id` INT UNSIGNED NOT NULL, "
                        + "`room_id` INT NOT NULL DEFAULT 0, "
                        + "`created_at` INT NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (`starts_at`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + REQUESTS_TABLE + "` ("
                        + "`user_id` INT UNSIGNED NOT NULL, "
                        + "`requested_at` INT NOT NULL, "
                        + "PRIMARY KEY (`user_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            }

            if (SchemaSupport.columnExists(connection, "permissions", PERMISSION)) return;

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("ALTER TABLE `permissions` ADD COLUMN `" + PERMISSION + "` ENUM('0','1') NOT NULL DEFAULT '0'");

                if (SchemaSupport.columnExists(connection, "permissions", SEED_PERMISSION)) {
                    statement.executeUpdate("UPDATE `permissions` SET `" + PERMISSION + "` = '1' WHERE `" + SEED_PERMISSION + "` <> '0'");
                }
            }

            Emulator.getGameEnvironment().getPermissionsManager().reload();
            LOGGER.info("Olympus UI -> permissions.{} added, seeded from {}.", PERMISSION, SEED_PERMISSION);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the events calendar", e);
        }
    }

    public static List<Entry> between(int from, int to) {
        List<Entry> entries = new ArrayList<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT e.starts_at, e.title, e.host_id, e.room_id, u.username, u.look "
                     + "FROM `" + TABLE + "` e LEFT JOIN users u ON u.id = e.host_id WHERE e.starts_at >= ? AND e.starts_at < ? ORDER BY e.starts_at")) {
            statement.setInt(1, from);
            statement.setInt(2, to);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    entries.add(new Entry(set.getInt("starts_at"), set.getString("title"), set.getInt("host_id"), set.getString("username"),
                            set.getString("look"), set.getInt("room_id")));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read the events calendar", e);
        }

        return entries;
    }

    public static List<Entry> upcoming(int now) {
        return between(slotStart(now), now + DAY);
    }

    /* The event runs in the room its host stands in when scheduling it. */
    public static boolean save(Habbo host, int startsAt, String rawTitle) {
        String title = cleanTitle(rawTitle);

        if (title.isEmpty() || !isSchedulable(startsAt, Emulator.getIntUnixTimestamp())) return false;

        Room room = host.getHabboInfo().getCurrentRoom();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO `" + TABLE + "` (starts_at, title, host_id, room_id, created_at) VALUES (?, ?, ?, ?, ?) "
                     + "ON DUPLICATE KEY UPDATE title = VALUES(title), host_id = VALUES(host_id), room_id = VALUES(room_id)")) {
            statement.setInt(1, startsAt);
            statement.setString(2, title);
            statement.setInt(3, host.getHabboInfo().getId());
            statement.setInt(4, room == null ? 0 : room.getId());
            statement.setInt(5, Emulator.getIntUnixTimestamp());
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save the event of slot {}", startsAt, e);
            return false;
        }
    }

    public static boolean delete(int startsAt) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + TABLE + "` WHERE starts_at = ?")) {
            statement.setInt(1, startsAt);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not delete the event of slot {}", startsAt, e);
            return false;
        }
    }

    public static boolean ask(int userId, int now) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO `" + REQUESTS_TABLE + "` (user_id, requested_at) VALUES (?, ?) "
                     + "ON DUPLICATE KEY UPDATE requested_at = VALUES(requested_at)")) {
            statement.setInt(1, userId);
            statement.setInt(2, now);
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not store the event request of user {}", userId, e);
            return false;
        }
    }

    private static int lastEventStart(Connection connection, int now) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT COALESCE(MAX(starts_at), 0) FROM `" + TABLE + "` WHERE starts_at <= ?")) {
            statement.setInt(1, now);

            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt(1) : 0;
            }
        }
    }

    /* {open requests, 1 when the user is among them}. */
    static int[] requests(int userId, int now) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*), COALESCE(SUM(user_id = ?), 0) FROM `" + REQUESTS_TABLE + "` WHERE requested_at > ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, requestsSince(lastEventStart(connection, now), now));

            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? new int[] {set.getInt(1), set.getInt(2)} : new int[] {0, 0};
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not count the event requests", e);
            return new int[] {0, 0};
        }
    }

    public static void sendSchedule(GameClient client, int from) {
        Habbo habbo = client.getHabbo();
        int[] requests = requests(habbo.getHabboInfo().getId(), Emulator.getIntUnixTimestamp());

        client.sendResponse(new EventsScheduleComposer(from, canManage(habbo), requests[0], requests[1] > 0, between(from, from + DAY)));
    }

    public static void sendUpcoming(Habbo habbo) {
        if (habbo == null || habbo.getClient() == null) return;

        int now = Emulator.getIntUnixTimestamp();
        habbo.getClient().sendResponse(new UpcomingEventsComposer(now, upcoming(now)));
    }

    public static void broadcastUpcoming() {
        int now = Emulator.getIntUnixTimestamp();
        List<Entry> entries = upcoming(now);

        for (Habbo habbo : Emulator.getGameEnvironment().getHabboManager().getOnlineHabbos().values()) {
            if (habbo.getClient() != null) habbo.getClient().sendResponse(new UpcomingEventsComposer(now, entries));
        }
    }
}
