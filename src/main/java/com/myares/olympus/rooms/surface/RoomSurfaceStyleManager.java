package com.myares.olympus.rooms.surface;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Floor and wall opacity / tint and background colour per room. Nothing here touches Room state: the values
 * only travel to clients and live in olympus_room_surface_style.
 */
public final class RoomSurfaceStyleManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(RoomSurfaceStyleManager.class);

    /* Both ways: floor alpha %, floor tint, wall alpha %, wall tint, background colour. */
    public static final int ROOM_SURFACE_STYLE = 4835;
    public static final int SET_ROOM_SURFACE_STYLE = 4836;

    private RoomSurfaceStyleManager() {
    }

    public static RoomSurfaceStyle load(int roomId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT floor_alpha, floor_tint, wall_alpha, wall_tint, background_color FROM " + RoomSurfaceStyleMigration.TABLE
                             + " WHERE room_id = ?")) {
            statement.setInt(1, roomId);
            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) {
                    return new RoomSurfaceStyle(roomId, set.getInt("floor_alpha"), set.getInt("floor_tint"),
                            set.getInt("wall_alpha"), set.getInt("wall_tint"), set.getInt("background_color"));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the surface style of room {}", roomId, e);
        }
        return RoomSurfaceStyle.defaults(roomId);
    }

    public static void sendRoomStyle(Habbo habbo, Room room) {
        if (room == null || habbo.getClient() == null) return;

        RoomSurfaceStyle style = load(room.getId());
        if (style.isDefault()) return;

        habbo.getClient().sendResponse(new RoomSurfaceStyleComposer(style));
    }

    /* A default style is a delete: the table only keeps real overrides. The room is told either way. */
    public static void save(Room room, RoomSurfaceStyle style, Habbo by) {
        if (style.isDefault()) {
            delete(style.roomId);
        } else {
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "INSERT INTO " + RoomSurfaceStyleMigration.TABLE
                                 + " (room_id, floor_alpha, floor_tint, wall_alpha, wall_tint, background_color, updated_by, updated_at)"
                                 + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
                                 + " ON DUPLICATE KEY UPDATE floor_alpha = VALUES(floor_alpha), floor_tint = VALUES(floor_tint),"
                                 + " wall_alpha = VALUES(wall_alpha), wall_tint = VALUES(wall_tint), background_color = VALUES(background_color),"
                                 + " updated_by = VALUES(updated_by), updated_at = VALUES(updated_at)")) {
                statement.setInt(1, style.roomId);
                statement.setInt(2, style.floorAlpha);
                statement.setInt(3, style.floorTint);
                statement.setInt(4, style.wallAlpha);
                statement.setInt(5, style.wallTint);
                statement.setInt(6, style.backgroundColor);
                statement.setInt(7, by == null ? 0 : by.getHabboInfo().getId());
                statement.setInt(8, Emulator.getIntUnixTimestamp());
                statement.executeUpdate();
            } catch (SQLException e) {
                LOGGER.error("Olympus UI -> could not save the surface style of room {}", style.roomId, e);
                return;
            }
        }

        room.sendComposer(new RoomSurfaceStyleComposer(style).compose());
    }

    public static void delete(int roomId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM " + RoomSurfaceStyleMigration.TABLE + " WHERE room_id = ?")) {
            statement.setInt(1, roomId);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not delete the surface style of room {}", roomId, e);
        }
    }
}
