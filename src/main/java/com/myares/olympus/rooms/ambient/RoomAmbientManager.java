package com.myares.olympus.rooms.ambient;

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
 * Colour grading per room. Nothing here touches Room state: the values only travel to
 * clients, which resolve the day cycle on hotel time, and live in olympus_room_ambient.
 */
public final class RoomAmbientManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(RoomAmbientManager.class);

    /*
     * Both ways: enabled, mode, fixed grade (color, brightness %, saturation %, contrast %),
     * keyframe count, then minute + grade per keyframe. 4837 ends with the hotel clock
     * (epoch seconds, zone id).
     */
    public static final int ROOM_AMBIENT = 4837;
    public static final int SET_ROOM_AMBIENT = 4838;

    private RoomAmbientManager() {
    }

    public static RoomAmbient load(int roomId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT enabled, mode, color, brightness, saturation, contrast, keyframes FROM "
                             + RoomAmbientMigration.TABLE + " WHERE room_id = ?")) {
            statement.setInt(1, roomId);
            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) {
                    return new RoomAmbient(roomId, set.getBoolean("enabled"), set.getInt("mode"),
                            new RoomAmbient.Grade(set.getInt("color"), set.getInt("brightness"),
                                    set.getInt("saturation"), set.getInt("contrast")),
                            RoomAmbient.decodeKeyframes(set.getString("keyframes")));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the ambient of room {}", roomId, e);
        }
        return RoomAmbient.defaults(roomId);
    }

    public static void sendRoomAmbient(Habbo habbo, Room room) {
        if (room == null || habbo.getClient() == null) return;

        /* An untouched room gets it too: the editor previews the cycle on the clock in the packet. */
        habbo.getClient().sendResponse(new RoomAmbientComposer(load(room.getId())));
    }

    /* A default ambient is a delete: the table only keeps real overrides. The room is told once the change is stored. */
    public static void save(Room room, RoomAmbient ambient, Habbo by) {
        if (ambient.isDefault()) {
            if (!delete(ambient.roomId)) return;
        } else {
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "INSERT INTO " + RoomAmbientMigration.TABLE
                                 + " (room_id, enabled, mode, color, brightness, saturation, contrast, keyframes, updated_by, updated_at)"
                                 + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
                                 + " ON DUPLICATE KEY UPDATE enabled = VALUES(enabled), mode = VALUES(mode), color = VALUES(color),"
                                 + " brightness = VALUES(brightness), saturation = VALUES(saturation), contrast = VALUES(contrast),"
                                 + " keyframes = VALUES(keyframes), updated_by = VALUES(updated_by), updated_at = VALUES(updated_at)")) {
                statement.setInt(1, ambient.roomId);
                statement.setBoolean(2, ambient.enabled);
                statement.setInt(3, ambient.mode);
                statement.setInt(4, ambient.fixed.color);
                statement.setInt(5, ambient.fixed.brightness);
                statement.setInt(6, ambient.fixed.saturation);
                statement.setInt(7, ambient.fixed.contrast);
                statement.setString(8, ambient.encodeKeyframes());
                statement.setInt(9, by == null ? 0 : by.getHabboInfo().getId());
                statement.setInt(10, Emulator.getIntUnixTimestamp());
                statement.executeUpdate();
            } catch (SQLException e) {
                LOGGER.error("Olympus UI -> could not save the ambient of room {}", ambient.roomId, e);
                return;
            }
        }

        room.sendComposer(new RoomAmbientComposer(ambient).compose());
    }

    private static boolean delete(int roomId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM " + RoomAmbientMigration.TABLE + " WHERE room_id = ?")) {
            statement.setInt(1, roomId);
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not delete the ambient of room {}", roomId, e);
            return false;
        }
    }
}
