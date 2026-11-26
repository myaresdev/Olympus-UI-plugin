package com.myares.olympus.snowwar;

import com.eu.habbo.Emulator;
import com.myares.olympus.db.SchemaSupport;
import com.myares.olympus.settings.SettingDefaults;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Everything SnowStorm stores in the database: the arena catalogue, the weekly scores, the
 * game token offers and each player's games, the arena room model the editor clones, the
 * settings and texts the engine reads and the two staff permissions. Every step only adds
 * what is missing, so values a hotel already tuned are left alone.
 */
public final class SnowWarMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(SnowWarMigration.class);

    public static final String[] TABLES = {"snowwar_arenas", "snowwar_scores", "snowwar_token_offers", "snowwar_game_tokens"};
    public static final String SAVE_COMMAND_PERMISSION = "cmd_snowwar_save";
    public static final String[] PERMISSIONS = {SnowWarManager.BUILD_PERMISSION, SAVE_COMMAND_PERMISSION};
    public static final String SEEDED_KEY = "olympus.snowwar.permissions_seeded";
    public static final String BASE_MODEL = "snowstorm_arena_1";
    public static final String ARCTIC_BACKGROUND = "gamecenter.snowwar.arctic.bg";
    private static final String MISSPELLED_ARCTIC_BACKGROUND = "gamecenter.snowwar.artic.bg";

    static final String[][] SETTINGS = {
            {"gamecenter.snowwar.enabled", "1"},
            {"gamecenter.snowwar.players.min", "2"},
            {"gamecenter.snowwar.game.start.time", "15"},
            {"gamecenter.snowwar.game.length.seconds", "180"},
            {"gamecenter.snowwar.preparing.seconds", "10"},
            {"gamecenter.snowwar.restart.seconds", "30"},
            {"gamecenter.snowwar.queue.match.max", "8"},
            {"gamecenter.snowwar.games.max.concurrent", "1"},
            {"gamecenter.snowwar.map.model.1", BASE_MODEL},
            {"gamecenter.snowwar.idle.timeout.seconds", "60"},
            {"gamecenter.snowwar.idle.warning.seconds", "15"},
            {ARCTIC_BACKGROUND, "https://images.habbo.com/c_images/DEV_tests/snst_bg_1_a_big.png"},
            {"gamecenter.snowwar.dragoncave.bg", "https://images.habbo.com/c_images/DEV_tests/snst_bg_2_big.png"},
            {"gamecenter.snowwar.fightnight.bg", "https://images.habbo.com/c_images/DEV_tests/snst_bg_3_noscale.png"},
            {"gamecenter.game.leave.block.seconds", "180"},
            {"gamecenter.games.free.daily", "10"},
            {SnowWarFriendActivity.ENABLED, "1"},
    };

    static final String[][] TEXTS = {
            {"commands.keys.cmd_snowwar_save", "snowwarsave"},
            {"commands.description.cmd_snowwar_save", ":snowwarsave - publish the SnowWar editor room layout"},
            {"commands.success.cmd_snowwar_save",
                    "SnowWar arena saved (%count% items, %ads% ad images). The next game uses the new layout."},
            {"commands.error.cmd_snowwar_save.wrong_room", "This room does not use the SnowWar arena model."},
            {"commands.error.cmd_snowwar_save.no_model", "The SnowWar room model row is missing in room_models."},
    };

    private SnowWarMigration() {
    }

    public static void run() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            createTables(connection);
            seedArenas(connection);
            seedTokenOffers(connection);
            seedBaseModel(connection);
            renameSetting(connection, MISSPELLED_ARCTIC_BACKGROUND, ARCTIC_BACKGROUND);
            seedSettings();
            seedTexts(connection);
            seedPermissions(connection);
        } catch (SQLException | IOException e) {
            LOGGER.error("Olympus UI -> could not prepare the SnowStorm tables", e);
        }
    }

    private static void createTables(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `snowwar_arenas` ("
                    + "`id` INT NOT NULL AUTO_INCREMENT, "
                    + "`name` VARCHAR(64) NOT NULL, "
                    + "`model_name` VARCHAR(100) NULL, "
                    + "`is_official` TINYINT(1) NOT NULL DEFAULT 0, "
                    + "`is_active` TINYINT(1) NOT NULL DEFAULT 0, "
                    + "`created_by` INT NULL, "
                    + "`created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                    + "`updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, "
                    + "PRIMARY KEY (`id`), "
                    + "UNIQUE KEY `uq_snowwar_arenas_model` (`model_name`), "
                    + "KEY `idx_snowwar_arenas_pool` (`is_active`, `is_official`, `id`)"
                    + ") AUTO_INCREMENT=1000");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `snowwar_scores` ("
                    + "`user_id` INT NOT NULL, "
                    + "`week_start` DATE NOT NULL, "
                    + "`score` BIGINT NOT NULL DEFAULT 0, "
                    + "`matches` INT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (`user_id`, `week_start`), "
                    + "KEY `idx_snowwar_scores_week_score` (`week_start`, `score`))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `snowwar_token_offers` ("
                    + "`id` INT NOT NULL AUTO_INCREMENT, "
                    + "`localization_id` VARCHAR(64) NOT NULL, "
                    + "`price_credits` INT NOT NULL DEFAULT 0, "
                    + "`price_points` INT NOT NULL DEFAULT 0, "
                    + "`points_type` INT NOT NULL DEFAULT 0, "
                    + "`games` INT NOT NULL DEFAULT 0, "
                    + "`enabled` ENUM('0','1') NOT NULL DEFAULT '1', "
                    + "`order_num` INT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (`id`), "
                    + "UNIQUE KEY `uk_snowwar_token_offers_localization` (`localization_id`))");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `snowwar_game_tokens` ("
                    + "`user_id` INT NOT NULL, "
                    + "`games` INT NOT NULL DEFAULT 0, "
                    + "`free_day` DATE NULL DEFAULT NULL, "
                    + "`free_used` INT NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (`user_id`))");
        }

        addColumn(connection, "snowwar_game_tokens", "free_day", "DATE NULL DEFAULT NULL");
        addColumn(connection, "snowwar_game_tokens", "free_used", "INT NOT NULL DEFAULT 0");
    }

    private static void addColumn(Connection connection, String table, String column, String definition) throws SQLException {
        if (SchemaSupport.columnExists(connection, table, column)) return;

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE `" + table + "` ADD COLUMN `" + column + "` " + definition);
        }
        LOGGER.info("Olympus UI -> column {}.{} created.", table, column);
    }

    /* The three official arenas are bundled with the plugin; their rows only name them. */
    private static void seedArenas(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT IGNORE INTO `snowwar_arenas` (`id`, `name`, `model_name`, `is_official`, `is_active`) VALUES (?, ?, ?, 1, 1)")) {
            for (SnowWarArenaDefinition arena : SnowWarArenaRepository.OFFICIAL_ARENAS) {
                insert.setInt(1, arena.id());
                insert.setString(2, arena.name());
                insert.setString(3, arena.modelName());
                insert.executeUpdate();
            }
        }
    }

    private static void seedTokenOffers(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet set = statement.executeQuery("SELECT 1 FROM `snowwar_token_offers` LIMIT 1")) {
            if (set.next()) return;
        }

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO `snowwar_token_offers` "
                    + "(`localization_id`, `price_credits`, `price_points`, `points_type`, `games`, `enabled`, `order_num`) VALUES "
                    + "('GET_SNOWWAR_TOKENS', 10, 0, 0, 10, '1', 1), "
                    + "('GET_SNOWWAR_TOKENS2', 80, 0, 0, 100, '1', 2), "
                    + "('GET_SNOWWAR_TOKENS3', 200, 0, 0, 300, '1', 3)");
        }
        LOGGER.info("Olympus UI -> SnowStorm game token offers seeded.");
    }

    /* The room model a custom arena starts from in the editor. */
    private static void seedBaseModel(Connection connection) throws SQLException, IOException {
        if (rowExists(connection, "SELECT 1 FROM `room_models` WHERE `name` = ?", BASE_MODEL)) return;

        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO `room_models` (`name`, `door_x`, `door_y`, `door_dir`, `heightmap`, `public_items`, `club_only`) "
                        + "VALUES (?, 0, 0, 2, ?, ?, '0')")) {
            insert.setString(1, BASE_MODEL);
            insert.setString(2, readResource("model_arena_1_heightmap.txt"));
            insert.setString(3, readResource("model_arena_1_items.txt"));
            insert.executeUpdate();
        }
        LOGGER.info("Olympus UI -> room_models.{} added.", BASE_MODEL);
    }

    /** A bundled model file as the CRLF separated text room_models stores. */
    static String readResource(String name) throws IOException {
        try (InputStream stream = SnowWarMigration.class.getResourceAsStream("/snowwar/" + name)) {
            if (stream == null) throw new IOException("Missing bundled SnowStorm file " + name);

            StringBuilder builder = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty()) continue;
                    if (builder.length() > 0) builder.append("\r\n");
                    builder.append(line);
                }
            }
            return builder.toString();
        }
    }

    private static void seedSettings() {
        for (String[] setting : SETTINGS) {
            // register() skips a key the hotel already has.
            SettingDefaults.register(Emulator.getConfig(), setting[0], setting[1]);
        }
    }

    /* A value the hotel set under the old key moves to the new one instead of being reseeded. */
    private static void renameSetting(Connection connection, String from, String to) throws SQLException {
        String exists = "SELECT 1 FROM `emulator_settings` WHERE `key` = ?";
        if (!rowExists(connection, exists, from) || rowExists(connection, exists, to)) return;

        try (PreparedStatement rename = connection.prepareStatement("UPDATE `emulator_settings` SET `key` = ? WHERE `key` = ?")) {
            rename.setString(1, to);
            rename.setString(2, from);
            rename.executeUpdate();
        }
        Emulator.getConfig().update(to, Emulator.getConfig().getValue(from));
        LOGGER.info("Olympus UI -> emulator_settings.{} renamed to {}.", from, to);
    }

    private static void seedTexts(Connection connection) throws SQLException {
        for (String[] text : TEXTS) {
            if (rowExists(connection, "SELECT 1 FROM `emulator_texts` WHERE `key` = ?", text[0])) continue;

            Emulator.getTexts().register(text[0], text[1]);
        }
    }

    /* Arena building and :snowwarsave start closed and are opened once for the highest rank. */
    private static void seedPermissions(Connection connection) throws SQLException {
        boolean ranksChanged = false;

        for (String column : PERMISSIONS) {
            if (SchemaSupport.columnExists(connection, "permissions", column)) continue;

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("ALTER TABLE `permissions` ADD COLUMN `" + column + "` ENUM('0','1','2') NOT NULL DEFAULT '0'");
            }
            LOGGER.info("Olympus UI -> permissions.{} added.", column);
            ranksChanged = true;
        }

        if (!rowExists(connection, "SELECT 1 FROM `emulator_settings` WHERE `key` = ?", SEEDED_KEY)) {
            int opened;

            try (Statement statement = connection.createStatement()) {
                opened = statement.executeUpdate("UPDATE `permissions` SET `" + PERMISSIONS[0] + "` = '1', `" + PERMISSIONS[1] + "` = '1' "
                        + "WHERE `level` = (SELECT `top` FROM (SELECT MAX(`level`) AS `top` FROM `permissions`) AS `ranks`)");
            }

            try (PreparedStatement insert = connection.prepareStatement("INSERT INTO `emulator_settings` (`key`, `value`) VALUES (?, ?)")) {
                insert.setString(1, SEEDED_KEY);
                insert.setString(2, "1");
                insert.executeUpdate();
            }

            LOGGER.info("Olympus UI -> SnowStorm arena building opened for {} rank(s).", opened);
            ranksChanged |= opened > 0;
        }

        if (ranksChanged) {
            Emulator.getGameEnvironment().getPermissionsManager().reload();
        }
    }

    private static boolean rowExists(Connection connection, String query, String key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setString(1, key);

            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        }
    }
}
