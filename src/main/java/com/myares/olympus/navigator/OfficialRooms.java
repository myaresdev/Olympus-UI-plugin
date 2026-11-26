package com.myares.olympus.navigator;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * The navigator's "official rooms" list (1229 in, 438 out). The emulator keeps {@code RequestPublicRoomsEvent}
 * empty and only knows public rooms that are already loaded; here {@code rooms.is_public} and
 * {@code rooms.is_staff_picked} are the source of truth and the rooms are loaded on demand.
 */
public final class OfficialRooms {
    private static final Logger LOGGER = LoggerFactory.getLogger(OfficialRooms.class);

    public static final int GET_OFFICIAL_ROOMS = 1229;
    public static final int OFFICIAL_ROOMS = 438;

    public static final int DEFAULT_MAX = 20;

    private OfficialRooms() {
    }

    public static List<Room> load() {
        List<Room> rooms = new ArrayList<>();
        int max = clampMax(Emulator.getConfig().getInt("olympus.navigator.official.max", DEFAULT_MAX));

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id FROM rooms WHERE is_public = '1' OR is_staff_picked = '1' ORDER BY is_public DESC, id ASC LIMIT ?")) {
            statement.setInt(1, max);
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    Room room = Emulator.getGameEnvironment().getRoomManager().loadRoom(set.getInt("id"));
                    if (room != null) rooms.add(room);
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load the official rooms", e);
        }

        return rooms;
    }

    static int clampMax(int max) {
        return max <= 0 ? DEFAULT_MAX : Math.min(max, 100);
    }
}
