package com.myares.olympus.wired;

import com.eu.habbo.Emulator;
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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who may open the Wired Creator Tools in a room. The tools are a staff feature: only the rank
 * named by {@code olympus.wired.rank_name} (default Founder) gets them, in every room and with
 * every permission. The per-room masks of Polaris' RoomWiredAccessService are kept in a plugin
 * table (and still saved) for the day the tools open up to other groups; today they are not consulted.
 */
public final class WiredAccess {
    private static final Logger LOGGER = LoggerFactory.getLogger(WiredAccess.class);

    public static final int WIRED_ROOM_SETTINGS_REQUEST = 10022;
    public static final int WIRED_ROOM_SETTINGS_SAVE = 10023;
    public static final int WIRED_ROOM_SETTINGS_DATA = 5102;

    public static final int EVERYONE = 1;
    public static final int USERS_WITH_RIGHTS = 2;
    public static final int GROUP_MEMBERS = 4;
    public static final int GROUP_ADMINS = 8;
    private static final int ALLOWED_INSPECT_MASK = EVERYONE | USERS_WITH_RIGHTS | GROUP_MEMBERS | GROUP_ADMINS;
    private static final int ALLOWED_MODIFY_MASK = USERS_WITH_RIGHTS | GROUP_MEMBERS | GROUP_ADMINS;

    public static final String TABLE = "olympus_wired_room_settings";
    static final String RANK_SETTING = "olympus.wired.rank_name";
    static final String DEFAULT_RANK = "Founder";

    /* room id -> { inspectMask, modifyMask }; absent = not loaded yet. */
    private static final Map<Integer, int[]> MASKS = new ConcurrentHashMap<>();

    private WiredAccess() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (SchemaSupport.tableExists(connection, TABLE)) return;

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                        + "`room_id` INT(11) NOT NULL, "
                        + "`inspect_mask` INT(11) NOT NULL DEFAULT 0, "
                        + "`modify_mask` INT(11) NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (`room_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            }
            LOGGER.info("Olympus UI -> table {} created.", TABLE);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create " + TABLE, e);
        }
    }

    public static int inspectMask(Room room) {
        return masks(room)[0];
    }

    public static int modifyMask(Room room) {
        return masks(room)[1];
    }

    public static boolean hasToolsRank(Habbo habbo) {
        if (habbo == null || habbo.getHabboInfo() == null || habbo.getHabboInfo().getRank() == null) return false;

        String required = Emulator.getConfig().getValue(RANK_SETTING, DEFAULT_RANK);
        String rankName = habbo.getHabboInfo().getRank().getName();

        return rankName != null && required != null && rankName.trim().equalsIgnoreCase(required.trim());
    }

    public static boolean canManage(Room room, Habbo habbo) {
        return room != null && hasToolsRank(habbo);
    }

    public static boolean canInspect(Room room, Habbo habbo) {
        return canManage(room, habbo);
    }

    public static boolean canModify(Room room, Habbo habbo) {
        return canManage(room, habbo);
    }

    /* Modify implies inspect, and group members imply group admins, exactly as the client toggles them. */
    public static void save(Room room, int requestedInspectMask, int requestedModifyMask) {
        int modifyMask = sanitize(requestedModifyMask, ALLOWED_MODIFY_MASK);
        int inspectMask = sanitize(requestedInspectMask, ALLOWED_INSPECT_MASK) | modifyMask;

        MASKS.put(room.getId(), new int[] {inspectMask, modifyMask});

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO `" + TABLE + "` (room_id, inspect_mask, modify_mask) VALUES (?, ?, ?)"
                             + " ON DUPLICATE KEY UPDATE inspect_mask = VALUES(inspect_mask), modify_mask = VALUES(modify_mask)")) {
            statement.setInt(1, room.getId());
            statement.setInt(2, inspectMask);
            statement.setInt(3, modifyMask);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save wired settings of room " + room.getId(), e);
        }

        publish(room);
    }

    /* Every client in the room re-evaluates its toolbar icon. */
    public static void publish(Room room) {
        if (room == null) return;

        for (Habbo habbo : room.getCurrentHabbos().values()) {
            send(room, habbo);
        }
    }

    public static void send(Room room, Habbo habbo) {
        if (habbo != null && habbo.getClient() != null) {
            habbo.getClient().sendResponse(new WiredRoomSettingsDataComposer(room, habbo));
        }
    }

    public static void forget(Room room) {
        if (room != null) MASKS.remove(room.getId());
    }

    private static int[] masks(Room room) {
        if (room == null) return new int[] {0, 0};

        int[] cached = MASKS.get(room.getId());
        if (cached != null) return cached;

        int[] loaded = load(room.getId());
        MASKS.put(room.getId(), loaded);
        return loaded;
    }

    private static int[] load(int roomId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT inspect_mask, modify_mask FROM `" + TABLE + "` WHERE room_id = ?")) {
            statement.setInt(1, roomId);
            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) {
                    int modifyMask = sanitize(set.getInt("modify_mask"), ALLOWED_MODIFY_MASK);
                    return new int[] {sanitize(set.getInt("inspect_mask"), ALLOWED_INSPECT_MASK) | modifyMask, modifyMask};
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load wired settings of room " + roomId, e);
        }

        return new int[] {0, 0};
    }

    private static int sanitize(int mask, int allowed) {
        int sanitized = mask & allowed;

        if ((sanitized & GROUP_MEMBERS) != 0) sanitized |= GROUP_ADMINS;

        return sanitized;
    }
}
