package com.myares.olympus.infostand;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.myares.olympus.db.SchemaSupport;
import com.myares.olympus.nickicons.NickIcons;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * The infostand decoration Olympus-UI's "Personalizza identità" window picks (background, stand,
 * overlay, card background, border). Olympus-UI sends it as packet 1031 and expects it back in the
 * RoomUserData trailing block; Arcturus knows neither, so the plugin stores it per user and
 * {@link NickIcons#syncRoom} rebroadcasts it to the room.
 */
public final class InfostandDecoration {
    private static final Logger LOGGER = LoggerFactory.getLogger(InfostandDecoration.class);

    public static final int SAVE_DECORATION = 1031;

    public static final String TABLE = "olympus_users_infostand";

    public static final class Decoration {
        public final int background;
        public final int stand;
        public final int overlay;
        public final int cardBackground;
        public final int border;

        public Decoration(int background, int stand, int overlay, int cardBackground, int border) {
            this.background = sanitizeId(background);
            this.stand = sanitizeId(stand);
            this.overlay = sanitizeId(overlay);
            this.cardBackground = sanitizeId(cardBackground);
            this.border = sanitizeId(border);
        }

        public boolean isDefault() {
            return this.background == 0 && this.stand == 0 && this.overlay == 0 && this.cardBackground == 0 && this.border == 0;
        }
    }

    public static final Decoration NONE = new Decoration(0, 0, 0, 0, 0);

    private InfostandDecoration() {
    }

    /* Olympus-UI uses null/0 for "default"; anything negative can only be a malformed packet. */
    static int sanitizeId(int id) {
        return Math.max(0, id);
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (SchemaSupport.tableExists(connection, TABLE)) return;

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                        + "`user_id` INT UNSIGNED NOT NULL, "
                        + "`background` INT NOT NULL DEFAULT 0, "
                        + "`stand` INT NOT NULL DEFAULT 0, "
                        + "`overlay` INT NOT NULL DEFAULT 0, "
                        + "`card_background` INT NOT NULL DEFAULT 0, "
                        + "`border` INT NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (`user_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            }
            LOGGER.info("Olympus UI -> table {} created.", TABLE);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not migrate {}", TABLE, e);
        }
    }

    public static Decoration load(int userId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT background, stand, overlay, card_background, border FROM `" + TABLE + "` WHERE user_id = ?")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) {
                    return new Decoration(set.getInt("background"), set.getInt("stand"), set.getInt("overlay"), set.getInt("card_background"), set.getInt("border"));
                }
            }
        } catch (SQLException e) {
            LOGGER.warn("Olympus UI -> could not load infostand decoration for user {}", userId, e);
        }

        return NONE;
    }

    public static void save(Habbo habbo, Decoration decoration) {
        int userId = habbo.getHabboInfo().getId();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO `" + TABLE + "` (user_id, background, stand, overlay, card_background, border) VALUES (?, ?, ?, ?, ?, ?) "
                     + "ON DUPLICATE KEY UPDATE background = VALUES(background), stand = VALUES(stand), overlay = VALUES(overlay), card_background = VALUES(card_background), border = VALUES(border)")) {
            statement.setInt(1, userId);
            statement.setInt(2, decoration.background);
            statement.setInt(3, decoration.stand);
            statement.setInt(4, decoration.overlay);
            statement.setInt(5, decoration.cardBackground);
            statement.setInt(6, decoration.border);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save infostand decoration for user {}", userId, e);
            return;
        }

        NickIcons.syncRoom(habbo);
    }
}
