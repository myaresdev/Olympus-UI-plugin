package com.myares.olympus.nickicons;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.modtool.WordFilterWord;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.myares.olympus.db.SchemaSupport;
import com.myares.olympus.settings.SettingDefaults;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Prefixes: a coloured tag shown next to the username. A player either buys one from the hotel's
 * catalog or composes a custom one (text, colours, emoji, effect, font) in Olympus-UI's
 * "Personalizza identità" window. An owned prefix keeps its own copy of the look, so retiring a
 * catalog row never changes what players already bought.
 */
public final class Prefixes {
    private static final Logger LOGGER = LoggerFactory.getLogger(Prefixes.class);

    public static final int PREFIX_RECEIVED = 7002;
    public static final int ACTIVE_PREFIX_UPDATED = 7003;
    public static final int SET_ACTIVE_PREFIX = 7012;
    public static final int DELETE_PREFIX = 7013;
    public static final int PURCHASE_PREFIX = 7014;
    public static final int PURCHASE_CATALOG_PREFIX = 7018;

    public static final String CATALOG_TABLE = "olympus_prefixes_catalog";
    public static final String OWNED_TABLE = "olympus_users_prefixes";

    public static final String PERMISSION_CUSTOM = "acc_prefix_custom";

    private static final String OWNED_COLUMNS = "id, text, color, icon, effect, font, display_name, catalog_prefix_id, is_custom, points, points_type, active";

    private static volatile Map<Integer, CatalogPrefix> catalog = Collections.emptyMap();

    /* A purchase reads the wallet and the owned list before it writes: one at a time per player. */
    private static final Set<Integer> PURCHASING = ConcurrentHashMap.newKeySet();

    public static final class CatalogPrefix {
        public final int id;
        public final String displayName;
        public final String text;
        public final String color;
        public final String icon;
        public final String effect;
        public final String font;
        public final int points;
        public final int pointsType;

        CatalogPrefix(int id, String displayName, String text, String color, String icon, String effect, String font, int points, int pointsType) {
            this.id = id;
            this.displayName = displayName;
            this.text = text;
            this.color = color;
            this.icon = icon;
            this.effect = effect;
            this.font = font;
            this.points = points;
            this.pointsType = pointsType;
        }
    }

    public static final class Prefix {
        public static final Prefix NONE = new Prefix(0, "", "", "", "", "", "", 0, false, 0, 0, false);

        public final int id;
        public final String text;
        public final String color;
        public final String icon;
        public final String effect;
        public final String font;
        public final String displayName;
        public final int catalogPrefixId;
        public final boolean custom;
        public final int points;
        public final int pointsType;
        public final boolean active;

        Prefix(int id, String text, String color, String icon, String effect, String font, String displayName, int catalogPrefixId, boolean custom, int points, int pointsType, boolean active) {
            this.id = id;
            this.text = text;
            this.color = color;
            this.icon = icon;
            this.effect = effect;
            this.font = font;
            this.displayName = displayName;
            this.catalogPrefixId = catalogPrefixId;
            this.custom = custom;
            this.points = points;
            this.pointsType = pointsType;
            this.active = active;
        }
    }

    private Prefixes() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (!SchemaSupport.tableExists(connection, CATALOG_TABLE)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE `" + CATALOG_TABLE + "` ("
                            + "`id` INT UNSIGNED NOT NULL AUTO_INCREMENT, "
                            + "`display_name` VARCHAR(64) NOT NULL DEFAULT '', "
                            + "`text` VARCHAR(64) NOT NULL, "
                            + "`color` VARCHAR(255) NOT NULL DEFAULT '#FFFFFF', "
                            + "`icon` VARCHAR(32) NOT NULL DEFAULT '', "
                            + "`effect` VARCHAR(32) NOT NULL DEFAULT '', "
                            + "`font` VARCHAR(32) NOT NULL DEFAULT '', "
                            + "`points` INT NOT NULL DEFAULT 0, "
                            + "`points_type` INT NOT NULL DEFAULT 0, "
                            + "`enabled` TINYINT(1) NOT NULL DEFAULT 1, "
                            + "`sort_order` INT NOT NULL DEFAULT 0, "
                            + "PRIMARY KEY (`id`)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                    // Priced in duckets like the nick icons. Nothing here reads as a hotel role.
                    statement.executeUpdate("INSERT INTO `" + CATALOG_TABLE + "` (display_name, text, color, effect, points, points_type, sort_order) VALUES "
                            + "('Rookie', 'Rookie', '#4CAF50', '', 150, 0, 1), "
                            + "('VIP', 'VIP', '#FFC107', 'gold', 600, 0, 2), "
                            + "('Legend', 'Legend', '#E91E63', 'rainbow', 1000, 0, 3)");
                }
                LOGGER.info("Olympus UI -> table {} created.", CATALOG_TABLE);
            }

            if (!SchemaSupport.tableExists(connection, OWNED_TABLE)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE `" + OWNED_TABLE + "` ("
                            + "`id` INT UNSIGNED NOT NULL AUTO_INCREMENT, "
                            + "`user_id` INT UNSIGNED NOT NULL, "
                            + "`text` VARCHAR(64) NOT NULL, "
                            + "`color` VARCHAR(255) NOT NULL DEFAULT '#FFFFFF', "
                            + "`icon` VARCHAR(32) NOT NULL DEFAULT '', "
                            + "`effect` VARCHAR(32) NOT NULL DEFAULT '', "
                            + "`font` VARCHAR(32) NOT NULL DEFAULT '', "
                            + "`display_name` VARCHAR(64) NOT NULL DEFAULT '', "
                            + "`catalog_prefix_id` INT UNSIGNED NOT NULL DEFAULT 0, "
                            + "`is_custom` TINYINT(1) NOT NULL DEFAULT 0, "
                            + "`points` INT NOT NULL DEFAULT 0, "
                            + "`points_type` INT NOT NULL DEFAULT 0, "
                            + "`active` TINYINT(1) NOT NULL DEFAULT 0, "
                            + "`purchased_at` INT UNSIGNED NOT NULL DEFAULT 0, "
                            + "PRIMARY KEY (`id`), KEY `olympus_users_prefixes_user` (`user_id`)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                }
                LOGGER.info("Olympus UI -> table {} created.", OWNED_TABLE);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create prefix tables", e);
        }

        for (String[] setting : PrefixPricing.DEFAULTS) {
            SettingDefaults.register(Emulator.getConfig(), setting[0], setting[1]);
        }

        reload();
    }

    public static synchronized void reload() {
        Map<Integer, CatalogPrefix> loaded = new LinkedHashMap<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT id, display_name, text, color, icon, effect, font, points, points_type FROM `" + CATALOG_TABLE + "` WHERE enabled = 1 ORDER BY sort_order, id");
             ResultSet set = statement.executeQuery()) {
            while (set.next()) {
                loaded.put(set.getInt("id"), new CatalogPrefix(set.getInt("id"), set.getString("display_name"), set.getString("text"), set.getString("color"),
                        set.getString("icon"), set.getString("effect"), set.getString("font"), set.getInt("points"), set.getInt("points_type")));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load prefix catalog", e);
            return;
        }

        catalog = Collections.unmodifiableMap(loaded);
        LOGGER.info("Olympus UI -> {} catalog prefixes loaded.", loaded.size());
    }

    public static List<CatalogPrefix> getCatalog() {
        return new ArrayList<>(catalog.values());
    }

    public static PrefixPricing pricing() {
        return PrefixPricing.fromConfig(Emulator.getConfig());
    }

    /* Newest first, the order the inventory lists them in. */
    public static List<Prefix> load(int userId) {
        List<Prefix> owned = new ArrayList<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT " + OWNED_COLUMNS + " FROM `" + OWNED_TABLE + "` WHERE user_id = ? ORDER BY id DESC")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) owned.add(read(set));
            }
        } catch (SQLException e) {
            LOGGER.warn("Olympus UI -> could not load prefixes for user {}", userId, e);
        }

        return owned;
    }

    public static Prefix active(int userId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT " + OWNED_COLUMNS + " FROM `" + OWNED_TABLE + "` WHERE user_id = ? AND active = 1 ORDER BY id DESC LIMIT 1")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) return read(set);
            }
        } catch (SQLException e) {
            LOGGER.warn("Olympus UI -> could not load the active prefix of user {}", userId, e);
        }

        return Prefix.NONE;
    }

    static Prefix active(List<Prefix> owned) {
        for (Prefix prefix : owned) {
            if (prefix.active) return prefix;
        }

        return Prefix.NONE;
    }

    private static Prefix read(ResultSet set) throws SQLException {
        return new Prefix(set.getInt("id"), set.getString("text"), set.getString("color"), set.getString("icon"), set.getString("effect"), set.getString("font"),
                set.getString("display_name"), set.getInt("catalog_prefix_id"), set.getInt("is_custom") == 1, set.getInt("points"), set.getInt("points_type"),
                set.getInt("active") == 1);
    }

    public static void sendOwned(Habbo habbo) {
        if (habbo == null || habbo.getClient() == null) return;

        habbo.getClient().sendResponse(new UserPrefixesComposer(load(habbo.getHabboInfo().getId())));
    }

    public static void purchaseCustom(Habbo habbo, String rawText, String color, String icon, String effect, String font) {
        int userId = habbo.getHabboInfo().getId();
        if (!PURCHASING.add(userId)) return;

        try {
            PrefixPricing pricing = pricing();
            if (!habbo.hasPermission(PERMISSION_CUSTOM)) {
                NickIcons.fail(habbo, "Il tuo rango non può creare prefissi personalizzati.");
                return;
            }

            String text = PrefixRules.cleanText(rawText, pricing.maxLength);
            if (text == null) {
                NickIcons.fail(habbo, "Il testo del prefisso deve avere da 1 a " + pricing.maxLength + " caratteri, senza simboli speciali.");
                return;
            }
            if (!PrefixRules.validColor(color, text) || !PrefixRules.validIcon(icon) || effect == null || !PrefixRules.EFFECTS.contains(effect)
                    || font == null || !PrefixRules.FONTS.contains(font)) {
                NickIcons.fail(habbo, "Prefisso non valido.");
                return;
            }
            if (PrefixRules.containsBlocked(text, blockedWords())) {
                NickIcons.fail(habbo, "Questo testo non è ammesso come prefisso.");
                return;
            }

            PrefixPricing.Cost cost = pricing.cost(!font.isEmpty());
            buy(habbo, pricing, cost, text, color, icon, effect, font, "", 0, true);
        } finally {
            PURCHASING.remove(userId);
        }
    }

    public static void purchaseCatalog(Habbo habbo, int catalogPrefixId) {
        int userId = habbo.getHabboInfo().getId();
        if (!PURCHASING.add(userId)) return;

        try {
            CatalogPrefix offer = catalog.get(catalogPrefixId);
            if (offer == null) {
                NickIcons.fail(habbo, "Questo prefisso non è più disponibile.");
                return;
            }

            for (Prefix prefix : load(userId)) {
                if (prefix.catalogPrefixId == offer.id) {
                    NickIcons.send(habbo);
                    return;
                }
            }

            buy(habbo, pricing(), PrefixPricing.Cost.of(offer.points, offer.pointsType), offer.text, offer.color, offer.icon, offer.effect, offer.font,
                    offer.displayName, offer.id, false);
        } finally {
            PURCHASING.remove(userId);
        }
    }

    private static void buy(Habbo habbo, PrefixPricing pricing, PrefixPricing.Cost cost, String text, String color, String icon, String effect, String font,
                            String displayName, int catalogPrefixId, boolean custom) {
        int userId = habbo.getHabboInfo().getId();

        if (count(userId) >= pricing.maxOwned) {
            NickIcons.fail(habbo, "Hai raggiunto il numero massimo di prefissi: eliminane uno dall'inventario.");
            return;
        }
        if (!canAfford(habbo, cost)) {
            NickIcons.fail(habbo, "Non hai abbastanza " + (cost.points.isEmpty() ? "crediti" : "punti") + ".");
            return;
        }

        int prefixId = 0;
        // Stored before the wallet is touched: a failed insert costs the player nothing.
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO `" + OWNED_TABLE + "` "
                     + "(user_id, text, color, icon, effect, font, display_name, catalog_prefix_id, is_custom, points, points_type, active, purchased_at) "
                     + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, userId);
            statement.setString(2, text);
            statement.setString(3, color);
            statement.setString(4, icon);
            statement.setString(5, effect);
            statement.setString(6, font);
            statement.setString(7, displayName);
            statement.setInt(8, catalogPrefixId);
            statement.setInt(9, custom ? 1 : 0);
            statement.setInt(10, cost.shownPoints());
            statement.setInt(11, cost.shownPointsType());
            statement.setInt(12, Emulator.getIntUnixTimestamp());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) prefixId = keys.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not store a prefix for user {}", userId, e);
        }

        if (prefixId == 0) {
            NickIcons.fail(habbo, "Acquisto non riuscito.");
            return;
        }

        take(habbo, cost);

        if (habbo.getClient() != null) {
            habbo.getClient().sendResponse(new PrefixReceivedComposer(
                    new Prefix(prefixId, text, color, icon, effect, font, displayName, catalogPrefixId, custom, cost.shownPoints(), cost.shownPointsType(), false)));
        }
        setActive(habbo, prefixId);
    }

    private static int count(int userId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM `" + OWNED_TABLE + "` WHERE user_id = ?")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt(1) : 0;
            }
        } catch (SQLException e) {
            LOGGER.warn("Olympus UI -> could not count the prefixes of user {}", userId, e);
            // Unknown count: refuse rather than let the limit be skipped.
            return Integer.MAX_VALUE;
        }
    }

    private static boolean canAfford(Habbo habbo, PrefixPricing.Cost cost) {
        if (habbo.getHabboInfo().getCredits() < cost.credits) return false;

        for (Map.Entry<Integer, Integer> points : cost.points.entrySet()) {
            if (habbo.getHabboInfo().getCurrencyAmount(points.getKey()) < points.getValue()) return false;
        }

        return true;
    }

    private static void take(Habbo habbo, PrefixPricing.Cost cost) {
        if (cost.credits > 0) habbo.giveCredits(-cost.credits);

        for (Map.Entry<Integer, Integer> points : cost.points.entrySet()) {
            habbo.givePoints(points.getKey(), -points.getValue());
        }
    }

    /* The hotel's word filter plus the words that would pass a player off as staff. */
    private static List<String> blockedWords() {
        List<String> words = PrefixRules.parseBlacklist(Emulator.getConfig().getValue(PrefixPricing.BLACKLIST_KEY, ""));

        for (WordFilterWord word : Emulator.getGameEnvironment().getWordFilter().getWords()) {
            words.add(word.key);
        }

        return words;
    }

    /* prefixId 0 clears the active prefix. */
    public static void setActive(Habbo habbo, int prefixId) {
        int userId = habbo.getHabboInfo().getId();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (prefixId > 0 && !owns(connection, userId, prefixId)) {
                NickIcons.fail(habbo, "Non possiedi questo prefisso.");
                return;
            }
            try (PreparedStatement statement = connection.prepareStatement("UPDATE `" + OWNED_TABLE + "` SET active = (id = ?) WHERE user_id = ?")) {
                statement.setInt(1, prefixId);
                statement.setInt(2, userId);
                statement.executeUpdate();
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not set active prefix {} for user {}", prefixId, userId, e);
            NickIcons.fail(habbo, "Salvataggio non riuscito.");
            return;
        }

        if (habbo.getClient() != null) habbo.getClient().sendResponse(new ActivePrefixUpdatedComposer(active(userId)));
        NickIcons.send(habbo);
        NickIcons.syncRoom(habbo);
    }

    public static void delete(Habbo habbo, int prefixId) {
        int userId = habbo.getHabboInfo().getId();
        boolean wasActive = active(userId).id == prefixId;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + OWNED_TABLE + "` WHERE user_id = ? AND id = ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, prefixId);
            if (statement.executeUpdate() == 0) {
                NickIcons.fail(habbo, "Non possiedi questo prefisso.");
                return;
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not delete prefix {} of user {}", prefixId, userId, e);
            NickIcons.fail(habbo, "Eliminazione non riuscita.");
            return;
        }

        if (wasActive && habbo.getClient() != null) habbo.getClient().sendResponse(new ActivePrefixUpdatedComposer(Prefix.NONE));
        sendOwned(habbo);
        NickIcons.send(habbo);
        if (wasActive) NickIcons.syncRoom(habbo);
    }

    private static boolean owns(Connection connection, int userId, int prefixId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM `" + OWNED_TABLE + "` WHERE user_id = ? AND id = ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, prefixId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        }
    }

    /* The look of a prefix as every prefix packet spells it: id, text, colour, emoji, effect, font. */
    static void writeLook(ServerMessage message, Prefix prefix) {
        message.appendInt(prefix.id);
        message.appendString(prefix.text);
        message.appendString(prefix.color);
        message.appendString(prefix.icon);
        message.appendString(prefix.effect);
        message.appendString(prefix.font);
    }
}
