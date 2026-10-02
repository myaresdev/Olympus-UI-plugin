package com.myares.olympus.rooms.style;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builders Tool cosmetics (opacity, size, tile offset, tint) per floor item.
 * Nothing here touches Room or HabboItem state: the values only travel to clients
 * and live in olympus_furni_style, so a plain DB round trip per operation is enough.
 */
public final class FurniStyleManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(FurniStyleManager.class);

    /* Server -> client, list of styles. Client -> server, one style. */
    public static final int FURNI_STYLE = 4830;
    public static final int BUILDERS_TOOL_STYLE = 4831;
    /* Client -> server, one partial style applied to every floor item of the room. */
    public static final int BUILDERS_TOOL_ROOM_STYLE = 4833;

    public static final int MASK_ALPHA = 1;
    public static final int MASK_SCALE = 2;
    public static final int MASK_OFFSET = 4;
    public static final int MASK_TINT = 8;

    private static final String COLUMNS = "s.item_id, s.alpha, s.scale, s.offset_x, s.offset_y, s.tint";

    private FurniStyleManager() {
    }

    public static List<FurniStyle> stylesInRoom(Room room) {
        List<FurniStyle> styles = new ArrayList<>();
        if (room == null) return styles;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT " + COLUMNS + " FROM " + FurniStyleMigration.TABLE + " s"
                             + " JOIN items i ON i.id = s.item_id WHERE i.room_id = ?")) {
            statement.setInt(1, room.getId());
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) styles.add(read(set));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load furni styles for room {}", room.getId(), e);
        }
        return styles;
    }

    public static void sendRoomStyles(Habbo habbo, Room room) {
        List<FurniStyle> styles = stylesInRoom(room);
        if (styles.isEmpty() || habbo.getClient() == null) return;

        habbo.getClient().sendResponse(new FurniStyleComposer(styles));
    }

    public static Map<Integer, FurniStyle> stylesByItem(Room room) {
        Map<Integer, FurniStyle> byItem = new HashMap<>();
        for (FurniStyle style : stylesInRoom(room)) byItem.put(style.itemId, style);
        return byItem;
    }

    /** Copies the masked fields of {@code patch} onto {@code base}, keeping base's item id. */
    public static FurniStyle merge(FurniStyle base, FurniStyle patch, int mask) {
        return new FurniStyle(base.itemId,
                (mask & MASK_ALPHA) != 0 ? patch.alpha : base.alpha,
                (mask & MASK_SCALE) != 0 ? patch.scale : base.scale,
                (mask & MASK_OFFSET) != 0 ? patch.offsetX : base.offsetX,
                (mask & MASK_OFFSET) != 0 ? patch.offsetY : base.offsetY,
                (mask & MASK_TINT) != 0 ? patch.tint : base.tint);
    }

    public static void save(Room room, HabboItem item, FurniStyle style, Habbo by) {
        if (!persist(style, by)) return;

        List<FurniStyle> one = new ArrayList<>(1);
        one.add(style);
        room.sendComposer(new FurniStyleComposer(one).compose());
    }

    /* One broadcast for the whole batch: a room-wide change may touch hundreds of items. */
    public static void saveAll(Room room, List<FurniStyle> styles, Habbo by) {
        List<FurniStyle> saved = new ArrayList<>(styles.size());
        for (FurniStyle style : styles) {
            if (persist(style, by)) saved.add(style);
        }
        if (!saved.isEmpty()) room.sendComposer(new FurniStyleComposer(saved).compose());
    }

    /* A default style is a delete: the table only keeps real overrides. */
    private static boolean persist(FurniStyle style, Habbo by) {
        if (style.isDefault()) {
            delete(style.itemId);
        } else {
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "INSERT INTO " + FurniStyleMigration.TABLE
                                 + " (item_id, alpha, scale, offset_x, offset_y, tint, updated_by, updated_at)"
                                 + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
                                 + " ON DUPLICATE KEY UPDATE alpha = VALUES(alpha), scale = VALUES(scale),"
                                 + " offset_x = VALUES(offset_x), offset_y = VALUES(offset_y), tint = VALUES(tint),"
                                 + " updated_by = VALUES(updated_by), updated_at = VALUES(updated_at)")) {
                statement.setInt(1, style.itemId);
                statement.setInt(2, style.alpha);
                statement.setInt(3, style.scale);
                statement.setInt(4, style.offsetX);
                statement.setInt(5, style.offsetY);
                statement.setInt(6, style.tint);
                statement.setInt(7, by == null ? 0 : by.getHabboInfo().getId());
                statement.setInt(8, Emulator.getIntUnixTimestamp());
                statement.executeUpdate();
            } catch (SQLException e) {
                LOGGER.error("Olympus UI -> could not save furni style for item {}", style.itemId, e);
                return false;
            }
        }
        return true;
    }

    public static void delete(int itemId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM " + FurniStyleMigration.TABLE + " WHERE item_id = ?")) {
            statement.setInt(1, itemId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not delete furni style for item {}", itemId, e);
        }
    }

    private static FurniStyle read(ResultSet set) throws SQLException {
        return new FurniStyle(set.getInt("item_id"), set.getInt("alpha"), set.getInt("scale"),
                set.getInt("offset_x"), set.getInt("offset_y"), set.getInt("tint"));
    }
}
