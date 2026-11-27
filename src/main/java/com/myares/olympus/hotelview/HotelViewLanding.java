package com.myares.olympus.hotelview;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.items.Item;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.messages.outgoing.inventory.AddHabboItemComposer;
import com.eu.habbo.messages.outgoing.inventory.InventoryRefreshComposer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.myares.olympus.db.SchemaSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Hotel view landing page: background/edge artwork, up to five promo slots and the Hall of Fame.
 * Ported from Polaris-Emulator's HotelViewManager (PR #512) so Arcturus answers the same packets
 * Olympus-UI already speaks (9409-9414). Editing is reserved to the ranks holding
 * {@link #PERMISSION_EDIT}.
 */
public final class HotelViewLanding {
    private static final Logger LOGGER = LoggerFactory.getLogger(HotelViewLanding.class);

    public static final int LANDING = 9409;
    public static final int LANDING_REQUEST = 9410;
    public static final int LANDING_SAVE = 9411;
    public static final int LANDING_SAVE_SCENE = 9412;
    public static final int LANDING_VOTE = 9413;
    public static final int LANDING_RESET_VOTES = 9414;

    public static final String PERMISSION_EDIT = "acc_hotelview_edit";

    public static final String SETTINGS_TABLE = "hotelview_landing_settings";
    public static final String SLOTS_TABLE = "hotelview_landing_slots";
    public static final String VOTES_TABLE = "hotelview_landing_votes";
    public static final String GOAL_REWARDS_TABLE = "hotelview_landing_goal_rewards";
    static final int MAX_SLOTS = 5;
    private static final String DEFAULT_LEFT_URL = "${images.url}/reception/it.png";
    private static final String DEFAULT_RIGHT_URL = "${images.url}/reception/sg_right.png";

    private static final long REFRESH_COALESCE_MS = 1000L;
    private static final long GOAL_REFRESH_MS = 60_000L;
    private static final AtomicBoolean REFRESH_SCHEDULED = new AtomicBoolean(false);
    private static final AtomicBoolean GOAL_REFRESH_STARTED = new AtomicBoolean(false);
    private static volatile String goalSignature = "";

    private static volatile Scene scene = Scene.EMPTY;
    private static volatile List<Slot> slots = Collections.emptyList();

    public static final class HallOfFameUser {
        public final int id;
        public final String username;
        public final String figure;
        public final String gender;

        HallOfFameUser(int id, String username, String figure, String gender) {
            this.id = id;
            this.username = username;
            this.figure = figure;
            this.gender = gender;
        }
    }

    public static final class Scene {
        public static final int DEFAULT_SCALE = 100;
        public static final int MIN_SCALE = 10;
        public static final int MAX_SCALE = 400;
        /* The own avatar faces south-east, as it always did on the hotel view. */
        public static final int DEFAULT_DIRECTION = 2;
        public static final String NO_ANIMATION = "";
        /* Per-rank layout of the Hall of Fame avatars, a JSON array the client owns; the plugin only keeps it well-formed. */
        public static final int MAX_HALL_OF_FAME_LAYOUT_LENGTH = 4096;
        /* Day/night windows for the background, a JSON array the client owns; same rule. */
        public static final int MAX_BACKGROUND_SCHEDULE_LENGTH = 4096;
        /* How many ranks the Hall of Fame shows, the owner's choice; the layout holds one entry per rank. */
        public static final int DEFAULT_HALL_OF_FAME_COUNT = 10;
        public static final int MAX_HALL_OF_FAME_COUNT = 20;
        public static final Set<String> ANIMATIONS = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
                NO_ANIMATION, "wave", "dance1", "dance2", "dance3", "dance4", "laugh", "blow", "idle", "sit", "lay")));

        public static final Scene EMPTY = new Scene("", "", "", "", -1, -1, -1, -1, -1, -1, -1, -1, false, "latest_registered", 0, Collections.<HallOfFameUser>emptyList(), DEFAULT_SCALE, DEFAULT_SCALE, DEFAULT_SCALE,
                -1, -1, DEFAULT_SCALE, DEFAULT_DIRECTION, NO_ANIMATION, "", "", DEFAULT_HALL_OF_FAME_COUNT);

        public final String backgroundUrl;
        public final String leftUrl;
        public final String rightUrl;
        public final String drapeUrl;
        public final int leftX;
        public final int leftY;
        public final int rightX;
        public final int rightY;
        public final int drapeX;
        public final int drapeY;
        public final int hallOfFameX;
        public final int hallOfFameY;
        public final boolean hallOfFameEnabled;
        public final String hallOfFameMode;
        public final int hallOfFameCurrencyType;
        public final List<HallOfFameUser> hallOfFameUsers;
        // Percent of the artwork's natural size, 100 = as shipped.
        public final int leftScale;
        public final int rightScale;
        public final int drapeScale;
        // The viewer's own avatar: a layer of its own, so moving the left artwork no longer drags it along.
        public final int avatarX;
        public final int avatarY;
        public final int avatarScale;
        public final int avatarDirection;
        public final String avatarAnimation;
        public final String hallOfFameLayout;
        public final String backgroundSchedule;
        public final int hallOfFameCount;

        public Scene(String backgroundUrl, String leftUrl, String rightUrl, String drapeUrl,
                     int leftX, int leftY, int rightX, int rightY, int drapeX, int drapeY,
                     int hallOfFameX, int hallOfFameY, boolean hallOfFameEnabled, String hallOfFameMode,
                     int hallOfFameCurrencyType, List<HallOfFameUser> hallOfFameUsers,
                     int leftScale, int rightScale, int drapeScale,
                     int avatarX, int avatarY, int avatarScale, int avatarDirection, String avatarAnimation,
                     String hallOfFameLayout, String backgroundSchedule, int hallOfFameCount) {
            this.backgroundUrl = backgroundUrl;
            this.leftUrl = leftUrl;
            this.rightUrl = rightUrl;
            this.drapeUrl = drapeUrl;
            this.leftX = leftX;
            this.leftY = leftY;
            this.rightX = rightX;
            this.rightY = rightY;
            this.drapeX = drapeX;
            this.drapeY = drapeY;
            this.hallOfFameX = hallOfFameX;
            this.hallOfFameY = hallOfFameY;
            this.hallOfFameEnabled = hallOfFameEnabled;
            this.hallOfFameMode = hallOfFameMode;
            this.hallOfFameCurrencyType = hallOfFameCurrencyType;
            this.hallOfFameUsers = hallOfFameUsers;
            this.leftScale = clampScale(leftScale);
            this.rightScale = clampScale(rightScale);
            this.drapeScale = clampScale(drapeScale);
            this.avatarX = avatarX;
            this.avatarY = avatarY;
            this.avatarScale = clampScale(avatarScale);
            this.avatarDirection = clampDirection(avatarDirection);
            this.avatarAnimation = normalizeAnimation(avatarAnimation);
            this.hallOfFameLayout = normalizeHallOfFameLayout(hallOfFameLayout);
            this.backgroundSchedule = normalizeJsonArray(backgroundSchedule, MAX_BACKGROUND_SCHEDULE_LENGTH);
            this.hallOfFameCount = clampHallOfFameCount(hallOfFameCount);
        }

        public static int clampScale(int scale) {
            if (scale <= 0) return DEFAULT_SCALE;
            return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
        }

        public static int clampDirection(int direction) {
            return direction >= 0 && direction <= 7 ? direction : DEFAULT_DIRECTION;
        }

        public static int clampHallOfFameCount(int count) {
            if (count <= 0) return DEFAULT_HALL_OF_FAME_COUNT;
            return Math.min(MAX_HALL_OF_FAME_COUNT, count);
        }

        public static String normalizeAnimation(String animation) {
            return animation != null && ANIMATIONS.contains(animation) ? animation : NO_ANIMATION;
        }

        public static String normalizeHallOfFameLayout(String layout) {
            return normalizeJsonArray(layout, MAX_HALL_OF_FAME_LAYOUT_LENGTH);
        }

        public static String normalizeJsonArray(String json, int maxLength) {
            if (json == null || json.isEmpty() || json.length() > maxLength) return "";
            try {
                return JsonParser.parseString(json).isJsonArray() ? json : "";
            } catch (RuntimeException e) {
                return "";
            }
        }
    }

    public static final class Slot {
        public final int id;
        public final boolean enabled;
        public final String type;
        public final String title;
        public final String body;
        public final String imageUrl;
        public final String buttonText;
        public final String link;
        public final int progress;
        public final String progressLabel;
        public final String configJson;

        public Slot(int id, boolean enabled, String type, String title, String body, String imageUrl,
                    String buttonText, String link, int progress, String progressLabel, String configJson) {
            this.id = id;
            this.enabled = enabled;
            this.type = type;
            this.title = title;
            this.body = body;
            this.imageUrl = imageUrl;
            this.buttonText = buttonText;
            this.link = link;
            this.progress = progress;
            this.progressLabel = progressLabel;
            this.configJson = configJson;
        }

        Slot withConfig(String newConfigJson) {
            return new Slot(id, enabled, type, title, body, imageUrl, buttonText, link, progress, progressLabel, newConfigJson);
        }
    }

    private HotelViewLanding() {
    }

    public static boolean canEdit(Habbo habbo) {
        return habbo != null && habbo.hasPermission(PERMISSION_EDIT);
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (!SchemaSupport.tableExists(connection, SETTINGS_TABLE)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE `" + SETTINGS_TABLE + "` ("
                            + "`id` TINYINT UNSIGNED NOT NULL, "
                            + "`background_url` VARCHAR(512) NOT NULL DEFAULT '', "
                            + "`left_url` VARCHAR(512) NOT NULL DEFAULT '', "
                            + "`right_url` VARCHAR(512) NOT NULL DEFAULT '', "
                            + "`drape_url` VARCHAR(512) NOT NULL DEFAULT '', "
                            + "`left_x` INT NOT NULL DEFAULT -1, "
                            + "`left_y` INT NOT NULL DEFAULT -1, "
                            + "`right_x` INT NOT NULL DEFAULT -1, "
                            + "`right_y` INT NOT NULL DEFAULT -1, "
                            + "`drape_x` INT NOT NULL DEFAULT -1, "
                            + "`drape_y` INT NOT NULL DEFAULT -1, "
                            + "`hall_of_fame_x` INT NOT NULL DEFAULT -1, "
                            + "`hall_of_fame_y` INT NOT NULL DEFAULT -1, "
                            + "`hall_of_fame_enabled` TINYINT(1) NOT NULL DEFAULT 0, "
                            + "`hall_of_fame_mode` VARCHAR(32) NOT NULL DEFAULT 'latest_registered', "
                            + "`hall_of_fame_currency_type` INT NOT NULL DEFAULT 0, "
                            + "`left_scale` INT NOT NULL DEFAULT 100, "
                            + "`right_scale` INT NOT NULL DEFAULT 100, "
                            + "`drape_scale` INT NOT NULL DEFAULT 100, "
                            + "`avatar_x` INT NOT NULL DEFAULT -1, "
                            + "`avatar_y` INT NOT NULL DEFAULT -1, "
                            + "`avatar_scale` INT NOT NULL DEFAULT 100, "
                            + "`avatar_direction` INT NOT NULL DEFAULT 2, "
                            + "`avatar_animation` VARCHAR(16) NOT NULL DEFAULT '', "
                            + "`hall_of_fame_layout` VARCHAR(4096) NOT NULL DEFAULT '', "
                            + "`background_schedule` VARCHAR(4096) NOT NULL DEFAULT '', "
                            + "`hall_of_fame_count` INT NOT NULL DEFAULT 10, "
                            + "PRIMARY KEY (`id`)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                    // Default scene: the Italian hotel artwork that ships with the nitro-assets, Hall of Fame on.
                    statement.executeUpdate("INSERT INTO `" + SETTINGS_TABLE + "` (id, background_url, left_url, right_url, drape_url, hall_of_fame_enabled) VALUES "
                            + "(1, '', '" + DEFAULT_LEFT_URL + "', '" + DEFAULT_RIGHT_URL + "', '', 1)");
                }
                LOGGER.info("Olympus UI -> table {} created.", SETTINGS_TABLE);
            }

            String[][] addedColumns = {
                    { "left_scale", "INT NOT NULL DEFAULT 100" },
                    { "right_scale", "INT NOT NULL DEFAULT 100" },
                    { "drape_scale", "INT NOT NULL DEFAULT 100" },
                    { "avatar_x", "INT NOT NULL DEFAULT -1" },
                    { "avatar_y", "INT NOT NULL DEFAULT -1" },
                    { "avatar_scale", "INT NOT NULL DEFAULT 100" },
                    { "avatar_direction", "INT NOT NULL DEFAULT 2" },
                    { "avatar_animation", "VARCHAR(16) NOT NULL DEFAULT ''" },
                    { "hall_of_fame_layout", "VARCHAR(4096) NOT NULL DEFAULT ''" },
                    { "background_schedule", "VARCHAR(4096) NOT NULL DEFAULT ''" },
                    { "hall_of_fame_count", "INT NOT NULL DEFAULT 10" },
            };
            for (String[] column : addedColumns) {
                if (SchemaSupport.columnExists(connection, SETTINGS_TABLE, column[0])) continue;

                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("ALTER TABLE `" + SETTINGS_TABLE + "` ADD COLUMN `" + column[0] + "` " + column[1]);
                }
                LOGGER.info("Olympus UI -> column {}.{} added.", SETTINGS_TABLE, column[0]);
            }

            if (!SchemaSupport.tableExists(connection, SLOTS_TABLE)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE `" + SLOTS_TABLE + "` ("
                            + "`id` TINYINT UNSIGNED NOT NULL, "
                            + "`enabled` TINYINT(1) NOT NULL DEFAULT 1, "
                            + "`type` VARCHAR(48) NOT NULL DEFAULT 'promotion', "
                            + "`title` VARCHAR(100) NOT NULL DEFAULT '', "
                            + "`body` VARCHAR(500) NOT NULL DEFAULT '', "
                            + "`image_url` VARCHAR(512) NOT NULL DEFAULT '', "
                            + "`button_text` VARCHAR(100) NOT NULL DEFAULT '', "
                            + "`link` VARCHAR(512) NOT NULL DEFAULT '', "
                            + "`progress` TINYINT UNSIGNED NOT NULL DEFAULT 0, "
                            + "`progress_label` VARCHAR(100) NOT NULL DEFAULT '', "
                            + "`config_json` TEXT NOT NULL, "
                            + "PRIMARY KEY (`id`)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                    statement.executeUpdate("INSERT INTO `" + SLOTS_TABLE + "` (id, enabled, type, title, body, image_url, button_text, link, progress, progress_label, config_json) VALUES "
                            + "(1, 1, 'bonus', 'Bonus Bag ogni 120 crediti!', '', '', 'Compra crediti', 'catalog/open/credits', 0, 'Mancano 120/120 crediti', '{}'), "
                            + "(2, 1, 'promotion', 'Benvenuto in Hotel', 'Scopri stanze, eventi e le ultime novità del catalogo.', '', 'Apri il Navigatore', 'navigator/show', 0, '', '{}'), "
                            + "(3, 1, 'promotion', 'Novità', 'Dai un''occhiata agli ultimi furni, offerte e attività.', '', 'Apri il Catalogo', 'catalog/open', 0, '', '{}'), "
                            + "(4, 1, 'promotion', 'Conosci nuovi amici', 'Visita le stanze pubbliche e scopri la community.', '', 'Trova stanze', 'navigator/show', 0, '', '{}'), "
                            + "(5, 1, 'promotion', 'Serve aiuto?', 'Leggi la guida dell''Hotel per capire come funziona tutto.', '', 'Apri l''Aiuto', 'help/show', 0, '', '{}')");
                }
                LOGGER.info("Olympus UI -> table {} created.", SLOTS_TABLE);
            }

            if (!SchemaSupport.tableExists(connection, VOTES_TABLE)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE `" + VOTES_TABLE + "` ("
                            + "`slot_id` TINYINT UNSIGNED NOT NULL, "
                            + "`user_id` INT UNSIGNED NOT NULL, "
                            + "`option_id` TINYINT UNSIGNED NOT NULL, "
                            + "PRIMARY KEY (`slot_id`, `user_id`), "
                            + "KEY `hotelview_landing_votes_option` (`slot_id`, `option_id`)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                }
                LOGGER.info("Olympus UI -> table {} created.", VOTES_TABLE);
            }

            if (!SchemaSupport.tableExists(connection, GOAL_REWARDS_TABLE)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE `" + GOAL_REWARDS_TABLE + "` ("
                            + "`slot_id` TINYINT UNSIGNED NOT NULL, "
                            + "`user_id` INT UNSIGNED NOT NULL, "
                            + "`rewarded_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                            + "PRIMARY KEY (`slot_id`, `user_id`)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                }
                LOGGER.info("Olympus UI -> table {} created.", GOAL_REWARDS_TABLE);
            }
            seedUntouchedPolarisDefaults(connection);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create hotel view landing tables", e);
        }

        reload();
        goalSignature = goalSignatureOf(slots);
        startGoalRefresh();
        HotelClock.start();
    }

    /* Hotel-wide goal metrics (respects, online time...) change outside the landing packets, so the
       cached slots are re-read every minute and pushed only when a goal's progress actually moved. */
    private static void startGoalRefresh() {
        if (!GOAL_REFRESH_STARTED.compareAndSet(false, true)) return;

        Emulator.getThreading().run(new Runnable() {
            @Override
            public void run() {
                try {
                    if (hasActiveGoal(slots)) {
                        reload();
                        String signature = goalSignatureOf(slots);
                        if (!signature.equals(goalSignature)) {
                            goalSignature = signature;
                            broadcast();
                        }
                        awardCompletedGoals(Emulator.getGameEnvironment().getHabboManager().getOnlineHabbos().values());
                    }
                } catch (RuntimeException e) {
                    LOGGER.warn("Olympus UI -> community goal refresh failed", e);
                } finally {
                    Emulator.getThreading().run(this, GOAL_REFRESH_MS);
                }
            }
        }, GOAL_REFRESH_MS);
    }

    private static boolean hasActiveGoal(List<Slot> current) {
        for (Slot slot : current) {
            if (slot.enabled && "communitygoal".equals(slot.type) && getGoal(slot.configJson) != null) return true;
        }
        return false;
    }

    private static String goalSignatureOf(List<Slot> current) {
        StringBuilder builder = new StringBuilder();
        for (Slot slot : current) {
            if (!"communitygoal".equals(slot.type)) continue;
            JsonObject config = parseObject(slot.configJson);
            builder.append(slot.id).append('=').append(config != null && config.has("goalProgress") ? config.get("goalProgress").getAsLong() : -1).append(';');
        }
        return builder.toString();
    }

    /* A database imported from Polaris already has the tables, with an empty scene and English slots: give it the same defaults. */
    private static void seedUntouchedPolarisDefaults(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            int updated = statement.executeUpdate("UPDATE `" + SETTINGS_TABLE + "` SET left_url = '" + DEFAULT_LEFT_URL + "', right_url = '" + DEFAULT_RIGHT_URL + "', hall_of_fame_enabled = 1 "
                    + "WHERE id = 1 AND background_url = '' AND left_url = '' AND right_url = '' AND drape_url = '' AND hall_of_fame_enabled = 0");
            updated += statement.executeUpdate("UPDATE `" + SLOTS_TABLE + "` SET title = 'Bonus Bag ogni 120 crediti!', button_text = 'Compra crediti', progress = 0, progress_label = 'Mancano 120/120 crediti' WHERE id = 1 AND title = 'Bonus Bag II every 120 credits!'");
            updated += statement.executeUpdate("UPDATE `" + SLOTS_TABLE + "` SET title = 'Benvenuto in Hotel', body = 'Scopri stanze, eventi e le ultime novità del catalogo.', button_text = 'Apri il Navigatore' WHERE id = 2 AND title = 'Welcome to the Hotel'");
            updated += statement.executeUpdate("UPDATE `" + SLOTS_TABLE + "` SET title = 'Novità', body = 'Dai un''occhiata agli ultimi furni, offerte e attività.', button_text = 'Apri il Catalogo' WHERE id = 3 AND title = 'What''s new?'");
            updated += statement.executeUpdate("UPDATE `" + SLOTS_TABLE + "` SET title = 'Conosci nuovi amici', body = 'Visita le stanze pubbliche e scopri la community.', button_text = 'Trova stanze' WHERE id = 4 AND title = 'Meet new friends'");
            updated += statement.executeUpdate("UPDATE `" + SLOTS_TABLE + "` SET title = 'Serve aiuto?', body = 'Leggi la guida dell''Hotel per capire come funziona tutto.', button_text = 'Apri l''Aiuto' WHERE id = 5 AND title = 'Need help?'");

            if (updated > 0) LOGGER.info("Olympus UI -> hotel view landing defaults applied ({} rows).", updated);
        }
    }

    public static Scene getScene() {
        return scene;
    }

    public static void send(Habbo habbo) {
        if (habbo == null || habbo.getClient() == null) return;

        habbo.getClient().sendResponse(new HotelViewLandingComposer(canEdit(habbo), scene, getSlotsForUser(habbo.getHabboInfo().getId())));
        awardCompletedGoals(Collections.singletonList(habbo));
    }

    public static List<Slot> getSlotsForUser(int userId) {
        if (userId <= 0) return slots;

        Map<Integer, Integer> userVotes = new HashMap<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT slot_id, option_id FROM `" + VOTES_TABLE + "` WHERE user_id = ?")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) userVotes.put(set.getInt("slot_id"), set.getInt("option_id"));
            }
        } catch (SQLException e) {
            LOGGER.warn("Olympus UI -> could not load hotel view votes for user {}", userId, e);
            return slots;
        }

        return applyUserVotes(userVotes);
    }

    private static List<Slot> applyUserVotes(Map<Integer, Integer> userVotes) {
        if (userVotes == null || userVotes.isEmpty()) return slots;

        List<Slot> result = new ArrayList<>(slots.size());

        for (Slot slot : slots) {
            Integer optionId = userVotes.get(slot.id);
            result.add(optionId == null ? slot : slot.withConfig(withUserVote(slot.configJson, optionId)));
        }

        return result;
    }

    public static synchronized void reload() {
        Scene loadedScene = Scene.EMPTY;
        List<Slot> loadedSlots = new ArrayList<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT background_url, left_url, right_url, drape_url, left_x, left_y, right_x, right_y, drape_x, drape_y, hall_of_fame_x, hall_of_fame_y, hall_of_fame_enabled, hall_of_fame_mode, hall_of_fame_currency_type, left_scale, right_scale, drape_scale, avatar_x, avatar_y, avatar_scale, avatar_direction, avatar_animation, hall_of_fame_layout, background_schedule, hall_of_fame_count FROM `" + SETTINGS_TABLE + "` WHERE id = 1");
                 ResultSet set = statement.executeQuery()) {
                if (set.next()) {
                    boolean hallOfFameEnabled = set.getBoolean("hall_of_fame_enabled");
                    String hallOfFameMode = normalizeHallOfFameMode(value(set.getString("hall_of_fame_mode")));
                    int hallOfFameCurrencyType = Math.max(0, set.getInt("hall_of_fame_currency_type"));
                    int hallOfFameCount = Scene.clampHallOfFameCount(set.getInt("hall_of_fame_count"));
                    loadedScene = new Scene(
                            value(set.getString("background_url")),
                            value(set.getString("left_url")),
                            value(set.getString("right_url")),
                            value(set.getString("drape_url")),
                            set.getInt("left_x"), set.getInt("left_y"),
                            set.getInt("right_x"), set.getInt("right_y"),
                            set.getInt("drape_x"), set.getInt("drape_y"),
                            set.getInt("hall_of_fame_x"), set.getInt("hall_of_fame_y"),
                            hallOfFameEnabled, hallOfFameMode, hallOfFameCurrencyType,
                            hallOfFameEnabled ? loadHallOfFameUsers(connection, hallOfFameMode, hallOfFameCurrencyType, hallOfFameCount) : Collections.<HallOfFameUser>emptyList(),
                            set.getInt("left_scale"), set.getInt("right_scale"), set.getInt("drape_scale"),
                            set.getInt("avatar_x"), set.getInt("avatar_y"), set.getInt("avatar_scale"), set.getInt("avatar_direction"), value(set.getString("avatar_animation")),
                            value(set.getString("hall_of_fame_layout")), value(set.getString("background_schedule")), hallOfFameCount);
                }
            }

            Map<Integer, Map<Integer, Integer>> voteCounts = loadVoteCounts(connection);

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT id, enabled, type, title, body, image_url, button_text, link, progress, progress_label, config_json FROM `" + SLOTS_TABLE + "` ORDER BY id");
                 ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    int id = set.getInt("id");
                    if (id > MAX_SLOTS) continue;

                    String type = value(set.getString("type"));
                    loadedSlots.add(new Slot(
                            id,
                            set.getBoolean("enabled"),
                            type,
                            value(set.getString("title")),
                            value(set.getString("body")),
                            value(set.getString("image_url")),
                            value(set.getString("button_text")),
                            value(set.getString("link")),
                            set.getInt("progress"),
                            value(set.getString("progress_label")),
                            withGoalProgress(connection, id, type, withRuntimeConfig(connection, type, withVoteCounts(value(set.getString("config_json")), voteCounts.get(id))))));
                }
            }
        } catch (SQLException e) {
            LOGGER.warn("Olympus UI -> hotel view landing data could not be loaded, keeping the previous one", e);
            return;
        }

        scene = loadedScene;
        slots = Collections.unmodifiableList(loadedSlots);
    }

    public static synchronized boolean saveSlot(Slot slot) {
        if (slot.id < 1 || slot.id > MAX_SLOTS) return false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE `" + SLOTS_TABLE + "` SET enabled = ?, type = ?, title = ?, body = ?, image_url = ?, button_text = ?, link = ?, progress = ?, progress_label = ?, config_json = ? WHERE id = ?")) {
            statement.setBoolean(1, slot.enabled);
            statement.setString(2, slot.type);
            statement.setString(3, slot.title);
            statement.setString(4, slot.body);
            statement.setString(5, slot.imageUrl);
            statement.setString(6, slot.buttonText);
            statement.setString(7, slot.link);
            statement.setInt(8, Math.max(0, Math.min(100, slot.progress)));
            statement.setString(9, slot.progressLabel);
            statement.setString(10, withoutRuntimeVoteConfig(slot.configJson));
            statement.setInt(11, slot.id);

            if (statement.executeUpdate() != 1) return false;

            reload();
            broadcast();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> failed to save hotel view slot {}", slot.id, e);
            return false;
        }
    }

    public static synchronized boolean saveScene(Scene next) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE `" + SETTINGS_TABLE + "` SET background_url = ?, left_url = ?, right_url = ?, drape_url = ?, left_x = ?, left_y = ?, right_x = ?, right_y = ?, drape_x = ?, drape_y = ?, hall_of_fame_x = ?, hall_of_fame_y = ?, hall_of_fame_enabled = ?, hall_of_fame_mode = ?, hall_of_fame_currency_type = ?, left_scale = ?, right_scale = ?, drape_scale = ?, avatar_x = ?, avatar_y = ?, avatar_scale = ?, avatar_direction = ?, avatar_animation = ?, hall_of_fame_layout = ?, background_schedule = ?, hall_of_fame_count = ? WHERE id = 1")) {
            statement.setString(1, next.backgroundUrl);
            statement.setString(2, next.leftUrl);
            statement.setString(3, next.rightUrl);
            statement.setString(4, next.drapeUrl);
            statement.setInt(5, next.leftX);
            statement.setInt(6, next.leftY);
            statement.setInt(7, next.rightX);
            statement.setInt(8, next.rightY);
            statement.setInt(9, next.drapeX);
            statement.setInt(10, next.drapeY);
            statement.setInt(11, next.hallOfFameX);
            statement.setInt(12, next.hallOfFameY);
            statement.setBoolean(13, next.hallOfFameEnabled);
            statement.setString(14, normalizeHallOfFameMode(next.hallOfFameMode));
            statement.setInt(15, Math.max(0, next.hallOfFameCurrencyType));
            statement.setInt(16, next.leftScale);
            statement.setInt(17, next.rightScale);
            statement.setInt(18, next.drapeScale);
            statement.setInt(19, next.avatarX);
            statement.setInt(20, next.avatarY);
            statement.setInt(21, next.avatarScale);
            statement.setInt(22, next.avatarDirection);
            statement.setString(23, next.avatarAnimation);
            statement.setString(24, next.hallOfFameLayout);
            statement.setString(25, next.backgroundSchedule);
            statement.setInt(26, next.hallOfFameCount);

            if (statement.executeUpdate() != 1) return false;

            reload();
            broadcast();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> failed to save hotel view scene", e);
            return false;
        }
    }

    public static synchronized boolean vote(int slotId, int optionId, Habbo habbo) {
        if (slotId < 1 || slotId > MAX_SLOTS || optionId < 1 || habbo == null) return false;

        Slot slot = findCommunityGoal(slotId);
        if (slot == null || getVoteOption(slot.configJson, optionId) == null) return false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT IGNORE INTO `" + VOTES_TABLE + "` (slot_id, user_id, option_id) VALUES (?, ?, ?)")) {
            statement.setInt(1, slotId);
            statement.setInt(2, habbo.getHabboInfo().getId());
            statement.setInt(3, optionId);

            if (statement.executeUpdate() == 1) {
                awardVoteRewards(habbo, slot.configJson, optionId);
                scheduleRefresh();
            }
            return true;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> failed to save community goal vote for slot {}", slotId, e);
            return false;
        }
    }

    public static synchronized boolean resetVotes(int slotId) {
        if (slotId < 1 || slotId > MAX_SLOTS || findCommunityGoal(slotId) == null) return false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + VOTES_TABLE + "` WHERE slot_id = ?");
             PreparedStatement rewards = connection.prepareStatement("DELETE FROM `" + GOAL_REWARDS_TABLE + "` WHERE slot_id = ?")) {
            statement.setInt(1, slotId);
            statement.executeUpdate();
            rewards.setInt(1, slotId);
            rewards.executeUpdate();
            reload();
            broadcast();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> failed to reset community goal votes for slot {}", slotId, e);
            return false;
        }
    }

    private static Slot findCommunityGoal(int slotId) {
        for (Slot slot : slots) {
            if (slot.id == slotId && "communitygoal".equals(slot.type)) return slot;
        }
        return null;
    }

    private static void scheduleRefresh() {
        if (!REFRESH_SCHEDULED.compareAndSet(false, true)) return;

        Emulator.getThreading().run(() -> {
            REFRESH_SCHEDULED.set(false);
            reload();
            broadcast();
        }, REFRESH_COALESCE_MS);
    }

    private static void broadcast() {
        Map<Integer, Map<Integer, Integer>> votesByUser = new HashMap<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT user_id, slot_id, option_id FROM `" + VOTES_TABLE + "`");
             ResultSet set = statement.executeQuery()) {
            while (set.next()) {
                Map<Integer, Integer> userVotes = votesByUser.get(set.getInt("user_id"));
                if (userVotes == null) {
                    userVotes = new HashMap<>();
                    votesByUser.put(set.getInt("user_id"), userVotes);
                }
                userVotes.put(set.getInt("slot_id"), set.getInt("option_id"));
            }
        } catch (SQLException e) {
            LOGGER.warn("Olympus UI -> could not load hotel view votes for broadcast", e);
        }

        for (Habbo habbo : Emulator.getGameEnvironment().getHabboManager().getOnlineHabbos().values()) {
            if (habbo == null || habbo.getClient() == null) continue;

            habbo.getClient().sendResponse(new HotelViewLandingComposer(canEdit(habbo), scene, applyUserVotes(votesByUser.get(habbo.getHabboInfo().getId()))));
        }
    }

    private static String value(String value) {
        return value == null ? "" : value;
    }

    static String normalizeHallOfFameMode(String mode) {
        if ("online_time".equals(mode) || "achievement_score".equals(mode) || "currency".equals(mode)) return mode;
        return "latest_registered";
    }

    private static List<HallOfFameUser> loadHallOfFameUsers(Connection connection, String mode, int currencyType, int count) throws SQLException {
        String query;
        switch (mode) {
            case "online_time":
                query = "SELECT u.id, u.username, u.look, u.gender FROM users u INNER JOIN users_settings s ON s.user_id = u.id ORDER BY s.online_time DESC, u.id DESC LIMIT ?";
                break;
            case "achievement_score":
                query = "SELECT u.id, u.username, u.look, u.gender FROM users u INNER JOIN users_settings s ON s.user_id = u.id ORDER BY s.achievement_score DESC, u.id DESC LIMIT ?";
                break;
            case "currency":
                query = "SELECT u.id, u.username, u.look, u.gender FROM users u INNER JOIN users_currency c ON c.user_id = u.id WHERE c.type = ? ORDER BY c.amount DESC, u.id DESC LIMIT ?";
                break;
            default:
                query = "SELECT id, username, look, gender FROM users ORDER BY account_created DESC, id DESC LIMIT ?";
        }

        List<HallOfFameUser> users = new ArrayList<>(count);

        try (PreparedStatement statement = connection.prepareStatement(query)) {
            int parameter = 1;

            if ("currency".equals(mode)) statement.setInt(parameter++, currencyType);
            statement.setInt(parameter, count);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    users.add(new HallOfFameUser(set.getInt("id"), value(set.getString("username")), value(set.getString("look")), value(set.getString("gender"))));
                }
            }
        }

        return users;
    }

    private static Map<Integer, Map<Integer, Integer>> loadVoteCounts(Connection connection) throws SQLException {
        Map<Integer, Map<Integer, Integer>> counts = new HashMap<>();

        try (PreparedStatement statement = connection.prepareStatement("SELECT slot_id, option_id, COUNT(*) AS votes FROM `" + VOTES_TABLE + "` GROUP BY slot_id, option_id");
             ResultSet set = statement.executeQuery()) {
            while (set.next()) {
                Map<Integer, Integer> slotCounts = counts.get(set.getInt("slot_id"));
                if (slotCounts == null) {
                    slotCounts = new HashMap<>();
                    counts.put(set.getInt("slot_id"), slotCounts);
                }
                slotCounts.put(set.getInt("option_id"), set.getInt("votes"));
            }
        }

        return counts;
    }

    private static JsonObject getVoteOption(String configJson, int optionId) {
        try {
            JsonElement parsed = JsonParser.parseString(configJson);
            if (!parsed.isJsonObject()) return null;

            JsonElement options = parsed.getAsJsonObject().get("voteOptions");
            if (options == null || !options.isJsonArray()) return null;

            for (JsonElement option : options.getAsJsonArray()) {
                if (!option.isJsonObject()) continue;

                JsonObject object = option.getAsJsonObject();
                if (object.has("id") && object.get("id").getAsInt() == optionId) return object;
            }
        } catch (RuntimeException ignored) {
        }

        return null;
    }

    private static void awardVoteRewards(Habbo habbo, String configJson, int optionId) {
        giveReward(habbo, getVoteOption(configJson, optionId));
    }

    private static JsonObject parseObject(String json) {
        try {
            JsonElement parsed = JsonParser.parseString(json);
            return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /* goal: { metric, target, endsAt?, reward?: { badgeCode?, furniId?, currencyType?, currencyAmount? } } */
    static JsonObject getGoal(String configJson) {
        JsonObject config = parseObject(configJson);
        if (config == null || !config.has("goal") || !config.get("goal").isJsonObject()) return null;

        JsonObject goal = config.getAsJsonObject("goal");
        return !text(goal, "metric").isEmpty() && getPositiveInt(goal, "target") > 0 ? goal : null;
    }

    private static JsonObject goalReward(Slot slot) {
        JsonObject goal = getGoal(slot.configJson);

        return goal != null && goal.has("reward") && goal.get("reward").isJsonObject() ? goal.getAsJsonObject("reward") : null;
    }

    /* The config is JSON written by the staff: a field of the wrong type reads as empty instead of throwing out of reload(). */
    static String text(JsonObject object, String key) {
        JsonElement element = object.get(key);

        return element != null && element.isJsonPrimitive() ? value(element.getAsString()) : "";
    }

    private static String withGoalProgress(Connection connection, int slotId, String type, String configJson) {
        if (!"communitygoal".equals(type)) return configJson;

        JsonObject goal = getGoal(configJson);
        JsonObject config = parseObject(configJson);
        if (goal == null || config == null) return configJson;

        config.addProperty("goalProgress", loadGoalProgress(connection, slotId, text(goal, "metric")));
        return config.toString();
    }

    private static long loadGoalProgress(Connection connection, int slotId, String metric) {
        String query;
        switch (metric) {
            case "respects": query = "SELECT COALESCE(SUM(respects_received), 0) FROM users_settings"; break;
            case "online_hours": query = "SELECT COALESCE(SUM(online_time), 0) DIV 3600 FROM users_settings"; break;
            case "achievement_score": query = "SELECT COALESCE(SUM(achievement_score), 0) FROM users_settings"; break;
            case "members": query = "SELECT COUNT(*) FROM users"; break;
            case "votes": query = "SELECT COUNT(*) FROM `" + VOTES_TABLE + "` WHERE slot_id = " + slotId; break;
            case "online_now": return Emulator.getGameEnvironment().getHabboManager().getOnlineCount();
            default: return 0L;
        }

        try (PreparedStatement statement = connection.prepareStatement(query);
             ResultSet set = statement.executeQuery()) {
            return set.next() ? Math.max(0L, set.getLong(1)) : 0L;
        } catch (SQLException e) {
            LOGGER.warn("Olympus UI -> community goal metric {} could not be read", metric, e);
            return 0L;
        }
    }

    private static boolean isGoalComplete(Slot slot) {
        JsonObject goal = getGoal(slot.configJson);
        JsonObject config = parseObject(slot.configJson);
        if (goal == null || config == null || !config.has("goalProgress")) return false;
        if (config.get("goalProgress").getAsLong() < getPositiveInt(goal, "target")) return false;

        if (goal.has("endsAt")) {
            try {
                if (Instant.parse(goal.get("endsAt").getAsString()).isBefore(Instant.now())) return false;
            } catch (RuntimeException ignored) {
            }
        }
        return true;
    }

    /* Completed goals pay their reward once per user: to the voters when the goal has a vote, otherwise
       to everybody who is online or opens the hotel view while the goal is complete. */
    private static void awardCompletedGoals(Iterable<Habbo> habbos) {
        List<Slot> completed = new ArrayList<>();
        for (Slot slot : slots) {
            if (slot.enabled && "communitygoal".equals(slot.type) && isGoalComplete(slot) && goalReward(slot) != null) completed.add(slot);
        }
        if (completed.isEmpty()) return;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement insert = connection.prepareStatement("INSERT IGNORE INTO `" + GOAL_REWARDS_TABLE + "` (slot_id, user_id) VALUES (?, ?)");
             PreparedStatement voted = connection.prepareStatement("SELECT 1 FROM `" + VOTES_TABLE + "` WHERE slot_id = ? AND user_id = ?")) {
            for (Habbo habbo : habbos) {
                if (habbo == null || habbo.getClient() == null) continue;
                int userId = habbo.getHabboInfo().getId();

                for (Slot slot : completed) {
                    JsonObject config = parseObject(slot.configJson);
                    if (config != null && config.has("voteOptions")) {
                        voted.setInt(1, slot.id);
                        voted.setInt(2, userId);
                        try (ResultSet set = voted.executeQuery()) {
                            if (!set.next()) continue;
                        }
                    }

                    insert.setInt(1, slot.id);
                    insert.setInt(2, userId);
                    if (insert.executeUpdate() == 1) {
                        giveReward(habbo, goalReward(slot));
                        habbo.alert("Obiettivo di comunità raggiunto: " + slot.title + "! La tua ricompensa è stata consegnata.");
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> failed to award community goal rewards", e);
        }
    }

    private static void giveReward(Habbo habbo, JsonObject option) {
        if (option == null || habbo == null) return;

        String badgeCode = text(option, "badgeCode").trim();
        if (!badgeCode.isEmpty()) habbo.addBadge(badgeCode);

        int furniId = getPositiveInt(option, "furniId");
        if (furniId > 0) {
            Item baseItem = Emulator.getGameEnvironment().getItemManager().getItem(furniId);
            if (baseItem != null) {
                HabboItem reward = Emulator.getGameEnvironment().getItemManager().createItem(habbo.getHabboInfo().getId(), baseItem, 0, 0, "");
                if (reward != null) {
                    habbo.getInventory().getItemsComponent().addItem(reward);
                    if (habbo.getClient() != null) {
                        habbo.getClient().sendResponse(new AddHabboItemComposer(reward));
                        habbo.getClient().sendResponse(new InventoryRefreshComposer());
                    }
                }
            }
        }

        int currencyAmount = getPositiveInt(option, "currencyAmount");
        if (currencyAmount > 0 && option.has("currencyType")) {
            try {
                int currencyType = option.get("currencyType").getAsInt();
                if (currencyType >= 0) habbo.givePoints(currencyType, currencyAmount);
            } catch (RuntimeException ignored) {
            }
        }
    }

    private static int getPositiveInt(JsonObject object, String key) {
        try {
            return object.has(key) ? Math.max(0, object.get(key).getAsInt()) : 0;
        } catch (RuntimeException ignored) {
            return 0;
        }
    }

    private static String withVoteCounts(String configJson, Map<Integer, Integer> counts) {
        try {
            JsonElement parsed = JsonParser.parseString(configJson);
            if (!parsed.isJsonObject()) return "{}";

            JsonObject config = parsed.getAsJsonObject();
            if (!config.has("voteOptions")) return config.toString();

            config.remove("userVote");
            JsonObject voteCounts = new JsonObject();
            if (counts != null) {
                for (Map.Entry<Integer, Integer> entry : counts.entrySet()) voteCounts.addProperty(String.valueOf(entry.getKey()), entry.getValue());
            }
            config.add("voteCounts", voteCounts);
            return config.toString();
        } catch (RuntimeException ignored) {
            return "{}";
        }
    }

    private static String withUserVote(String configJson, int optionId) {
        try {
            JsonElement parsed = JsonParser.parseString(configJson);
            if (!parsed.isJsonObject()) return configJson;

            JsonObject config = parsed.getAsJsonObject();
            config.addProperty("userVote", optionId);
            return config.toString();
        } catch (RuntimeException ignored) {
            return configJson;
        }
    }

    static String withoutRuntimeVoteConfig(String configJson) {
        try {
            JsonElement parsed = JsonParser.parseString(configJson);
            if (!parsed.isJsonObject()) return configJson;

            JsonObject config = parsed.getAsJsonObject();
            config.remove("userVote");
            config.remove("voteCounts");
            config.remove("goalProgress");
            return config.toString();
        } catch (RuntimeException ignored) {
            return configJson;
        }
    }

    /* Expiring-catalog-page slots pointed at a featured slot inherit its deadline and page from catalog_featured_pages. */
    private static String withRuntimeConfig(Connection connection, String type, String configJson) {
        if (!"expiringcatalogpage".equals(type) && !"expiringcatalogpagesmall".equals(type)) return configJson;

        try {
            JsonElement parsed = JsonParser.parseString(configJson);
            JsonObject config = parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();

            if (config.has("featuredSlot") && config.get("featuredSlot").getAsInt() >= 1) {
                try (PreparedStatement statement = connection.prepareStatement("SELECT expire_timestamp, page_name, page_id FROM catalog_featured_pages WHERE slot_id = ?")) {
                    statement.setInt(1, config.get("featuredSlot").getAsInt());

                    try (ResultSet set = statement.executeQuery()) {
                        if (set.next()) {
                            int timestamp = set.getInt("expire_timestamp");
                            String pageName = value(set.getString("page_name")).trim();
                            int pageId = set.getInt("page_id");

                            if (timestamp > 0) config.addProperty("endsAt", Instant.ofEpochSecond(timestamp).toString());
                            if (!pageName.isEmpty()) config.addProperty("catalogPage", pageName);
                            else if (pageId > 0) config.addProperty("catalogPage", String.valueOf(pageId));
                        }
                    }
                }
            }

            return config.toString();
        } catch (RuntimeException | SQLException ignored) {
            return configJson;
        }
    }
}
