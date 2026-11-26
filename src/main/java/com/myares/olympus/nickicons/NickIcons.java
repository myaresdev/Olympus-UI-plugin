package com.myares.olympus.nickicons;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.rooms.Room;
import com.eu.habbo.habbohotel.users.Habbo;
import com.myares.olympus.db.SchemaSupport;
import com.myares.olympus.infostand.InfostandDecoration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Nick icons: a small catalog of animated icons shown next to the username (Olympus-UI ships them as
 * {@code user_custom/nick_icons/<key>.gif}). Arcturus has no notion of them, so the plugin owns the
 * catalog, the purchases, the active icon and the display order, and answers the 7015-7019 packets
 * Olympus-UI's "Personalizza identità" window speaks. The same window sells prefixes: {@link Prefixes}
 * owns those, and their lists ride in the 7004 payload sent from here.
 */
public final class NickIcons {
    private static final Logger LOGGER = LoggerFactory.getLogger(NickIcons.class);

    public static final int USER_PREFIXES = 7001;
    public static final int USER_NICK_ICONS = 7004;
    public static final int PURCHASE_FAILED = 7005;
    public static final int REQUEST_PREFIXES = 7011;
    public static final int REQUEST_NICK_ICONS = 7015;
    public static final int PURCHASE_NICK_ICON = 7016;
    public static final int SET_ACTIVE_NICK_ICON = 7017;
    public static final int SET_DISPLAY_ORDER = 7019;

    public static final String DEFAULT_DISPLAY_ORDER = "icon-prefix-name";
    static final Set<String> DISPLAY_ORDERS = new HashSet<>(Arrays.asList(
            "icon-prefix-name", "prefix-icon-name", "name-icon-prefix", "name-prefix-icon", "icon-name-prefix", "prefix-name-icon"));

    public static final String CATALOG_TABLE = "olympus_nick_icons";
    public static final String OWNED_TABLE = "olympus_users_nick_icons";
    public static final String ORDER_TABLE = "olympus_users_display_order";

    /* Credits are not a points type in Arcturus: the catalog row uses -1 to charge credits instead. */
    public static final int POINTS_TYPE_CREDITS = -1;

    private static final long ROOM_SYNC_DELAY_MS = 1500L;

    private static volatile Map<Integer, CatalogIcon> catalog = Collections.emptyMap();

    public static final class CatalogIcon {
        public final int id;
        public final String iconKey;
        public final String displayName;
        public final int points;
        public final int pointsType;

        CatalogIcon(int id, String iconKey, String displayName, int points, int pointsType) {
            this.id = id;
            this.iconKey = iconKey;
            this.displayName = displayName;
            this.points = points;
            this.pointsType = pointsType;
        }
    }

    public static final class UserIcons {
        public final Set<Integer> owned;
        public final int activeId;
        public final String displayOrder;

        UserIcons(Set<Integer> owned, int activeId, String displayOrder) {
            this.owned = owned;
            this.activeId = activeId;
            this.displayOrder = displayOrder;
        }

        public String activeIconKey() {
            CatalogIcon icon = catalog.get(this.activeId);
            return icon == null ? "" : icon.iconKey;
        }
    }

    private NickIcons() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (!SchemaSupport.tableExists(connection, CATALOG_TABLE)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE `" + CATALOG_TABLE + "` ("
                            + "`id` INT UNSIGNED NOT NULL AUTO_INCREMENT, "
                            + "`icon_key` VARCHAR(64) NOT NULL, "
                            + "`display_name` VARCHAR(64) NOT NULL DEFAULT '', "
                            + "`points` INT NOT NULL DEFAULT 0, "
                            + "`points_type` INT NOT NULL DEFAULT 0, "
                            + "`enabled` TINYINT(1) NOT NULL DEFAULT 1, "
                            + "PRIMARY KEY (`id`), UNIQUE KEY `olympus_nick_icons_key` (`icon_key`)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                    // One row per gif shipped in olympus-ui/src/assets/images/user_custom/nick_icons, priced in duckets.
                    statement.executeUpdate("INSERT INTO `" + CATALOG_TABLE + "` (icon_key, display_name, points, points_type) VALUES "
                            + "('1', 'Stella', 250, 0), ('2', 'Cuore', 250, 0), ('3', 'Fulmine', 250, 0), "
                            + "('4', 'Corona', 500, 0), ('5', 'Diamante', 500, 0), ('6', 'Fiamma', 500, 0)");
                }
                LOGGER.info("Olympus UI -> table {} created.", CATALOG_TABLE);
            }

            if (!SchemaSupport.tableExists(connection, OWNED_TABLE)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE `" + OWNED_TABLE + "` ("
                            + "`user_id` INT UNSIGNED NOT NULL, "
                            + "`icon_id` INT UNSIGNED NOT NULL, "
                            + "`active` TINYINT(1) NOT NULL DEFAULT 0, "
                            + "`purchased_at` INT UNSIGNED NOT NULL DEFAULT 0, "
                            + "PRIMARY KEY (`user_id`, `icon_id`)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                }
                LOGGER.info("Olympus UI -> table {} created.", OWNED_TABLE);
            }

            if (!SchemaSupport.tableExists(connection, ORDER_TABLE)) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE `" + ORDER_TABLE + "` ("
                            + "`user_id` INT UNSIGNED NOT NULL, "
                            + "`display_order` VARCHAR(32) NOT NULL DEFAULT '" + DEFAULT_DISPLAY_ORDER + "', "
                            + "PRIMARY KEY (`user_id`)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
                }
                LOGGER.info("Olympus UI -> table {} created.", ORDER_TABLE);
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create nick icon tables", e);
        }

        reload();
    }

    public static synchronized void reload() {
        Map<Integer, CatalogIcon> loaded = new LinkedHashMap<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT id, icon_key, display_name, points, points_type FROM `" + CATALOG_TABLE + "` WHERE enabled = 1 ORDER BY id");
             ResultSet set = statement.executeQuery()) {
            while (set.next()) {
                loaded.put(set.getInt("id"), new CatalogIcon(set.getInt("id"), set.getString("icon_key"), set.getString("display_name"), set.getInt("points"), set.getInt("points_type")));
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not load nick icon catalog", e);
            return;
        }

        catalog = Collections.unmodifiableMap(loaded);
        LOGGER.info("Olympus UI -> {} nick icons loaded.", loaded.size());
    }

    public static List<CatalogIcon> getCatalog() {
        return new ArrayList<>(catalog.values());
    }

    public static CatalogIcon findByKey(String iconKey) {
        if (iconKey == null) return null;

        for (CatalogIcon icon : catalog.values()) {
            if (icon.iconKey.equalsIgnoreCase(iconKey)) return icon;
        }

        return null;
    }

    public static UserIcons load(int userId) {
        Set<Integer> owned = new HashSet<>();
        int activeId = 0;
        String displayOrder = DEFAULT_DISPLAY_ORDER;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement("SELECT icon_id, active FROM `" + OWNED_TABLE + "` WHERE user_id = ?")) {
                statement.setInt(1, userId);
                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) {
                        int iconId = set.getInt("icon_id");
                        owned.add(iconId);
                        if (set.getInt("active") == 1 && catalog.containsKey(iconId)) activeId = iconId;
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("SELECT display_order FROM `" + ORDER_TABLE + "` WHERE user_id = ?")) {
                statement.setInt(1, userId);
                try (ResultSet set = statement.executeQuery()) {
                    if (set.next()) displayOrder = normalizeOrder(set.getString("display_order"));
                }
            }
        } catch (SQLException e) {
            LOGGER.warn("Olympus UI -> could not load nick icons for user {}", userId, e);
        }

        return new UserIcons(owned, activeId, displayOrder);
    }

    public static void send(Habbo habbo) {
        if (habbo == null || habbo.getClient() == null) return;

        int userId = habbo.getHabboInfo().getId();
        habbo.getClient().sendResponse(new UserNickIconsComposer(getCatalog(), load(userId), Prefixes.pricing(), Prefixes.getCatalog(), Prefixes.load(userId)));
    }

    public static void purchase(Habbo habbo, String iconKey) {
        CatalogIcon icon = findByKey(iconKey);
        if (icon == null) {
            fail(habbo, "Icona non disponibile.");
            return;
        }

        int userId = habbo.getHabboInfo().getId();
        UserIcons current = load(userId);
        if (current.owned.contains(icon.id)) {
            setActive(habbo, icon.id);
            return;
        }

        if (!charge(habbo, icon)) {
            fail(habbo, "Non hai abbastanza " + (icon.pointsType == POINTS_TYPE_CREDITS ? "crediti" : "punti") + ".");
            return;
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO `" + OWNED_TABLE + "` (user_id, icon_id, active, purchased_at) VALUES (?, ?, 0, ?)")) {
            statement.setInt(1, userId);
            statement.setInt(2, icon.id);
            statement.setInt(3, Emulator.getIntUnixTimestamp());
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not store nick icon {} for user {}", icon.id, userId, e);
            refund(habbo, icon);
            fail(habbo, "Acquisto non riuscito.");
            return;
        }

        setActive(habbo, icon.id);
    }

    private static boolean charge(Habbo habbo, CatalogIcon icon) {
        if (icon.points <= 0) return true;

        if (icon.pointsType == POINTS_TYPE_CREDITS) {
            if (habbo.getHabboInfo().getCredits() < icon.points) return false;
            habbo.giveCredits(-icon.points);
            return true;
        }

        if (habbo.getHabboInfo().getCurrencyAmount(icon.pointsType) < icon.points) return false;
        habbo.givePoints(icon.pointsType, -icon.points);
        return true;
    }

    private static void refund(Habbo habbo, CatalogIcon icon) {
        if (icon.points <= 0) return;

        if (icon.pointsType == POINTS_TYPE_CREDITS) habbo.giveCredits(icon.points);
        else habbo.givePoints(icon.pointsType, icon.points);
    }

    /* iconId 0 clears the active icon. */
    public static void setActive(Habbo habbo, int iconId) {
        int userId = habbo.getHabboInfo().getId();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (iconId > 0 && !owns(connection, userId, iconId)) {
                fail(habbo, "Non possiedi questa icona.");
                return;
            }

            // One statement moves the flag, so a failure cannot leave the player without the icon they had.
            try (PreparedStatement statement = connection.prepareStatement("UPDATE `" + OWNED_TABLE + "` SET active = (icon_id = ?) WHERE user_id = ?")) {
                statement.setInt(1, iconId);
                statement.setInt(2, userId);
                statement.executeUpdate();
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not set active nick icon {} for user {}", iconId, userId, e);
            fail(habbo, "Salvataggio non riuscito.");
            return;
        }

        send(habbo);
        syncRoom(habbo);
    }

    private static boolean owns(Connection connection, int userId, int iconId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM `" + OWNED_TABLE + "` WHERE user_id = ? AND icon_id = ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, iconId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        }
    }

    public static void setDisplayOrder(Habbo habbo, String displayOrder) {
        int userId = habbo.getHabboInfo().getId();
        String order = normalizeOrder(displayOrder);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO `" + ORDER_TABLE + "` (user_id, display_order) VALUES (?, ?) ON DUPLICATE KEY UPDATE display_order = VALUES(display_order)")) {
            statement.setInt(1, userId);
            statement.setString(2, order);
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not save display order for user {}", userId, e);
            fail(habbo, "Salvataggio non riuscito.");
            return;
        }

        send(habbo);
        syncRoom(habbo);
    }

    static String normalizeOrder(String displayOrder) {
        return displayOrder != null && DISPLAY_ORDERS.contains(displayOrder) ? displayOrder : DEFAULT_DISPLAY_ORDER;
    }

    static void fail(Habbo habbo, String message) {
        if (habbo.getClient() == null) return;

        habbo.getClient().sendResponse(new NickIconPurchaseFailedComposer(message));
        send(habbo);
    }

    /* Tell the whole room what to show next to this user's name and on their infostand. */
    public static void syncRoom(Habbo habbo) {
        Room room = habbo.getHabboInfo().getCurrentRoom();
        if (room == null || habbo.getRoomUnit() == null) return;

        int userId = habbo.getHabboInfo().getId();
        room.sendComposer(new RoomUnitCustomizationComposer(habbo, load(userId), Prefixes.active(userId), InfostandDecoration.load(userId)).compose());
    }

    /**
     * On room enter the stock composers describe the users without icons, prefix or infostand decoration
     * (the Arcturus dialect of RoomUsersComposer has no slot for them). Once the client has the
     * units, send every customisation in the room to the newcomer and the newcomer's to everyone.
     */
    public static void onHabboAddedToRoom(Habbo habbo, Room room) {
        if (habbo == null || room == null) return;

        Emulator.getThreading().run(() -> {
            if (habbo.getClient() == null || habbo.getHabboInfo().getCurrentRoom() != room) return;

            for (Habbo other : room.getHabbos()) {
                if (other == habbo || other.getRoomUnit() == null) continue;

                int otherId = other.getHabboInfo().getId();
                UserIcons icons = load(otherId);
                Prefixes.Prefix prefix = Prefixes.active(otherId);
                InfostandDecoration.Decoration decoration = InfostandDecoration.load(otherId);
                if (icons.activeId == 0 && prefix.id == 0 && DEFAULT_DISPLAY_ORDER.equals(icons.displayOrder) && decoration.isDefault()) continue;

                habbo.getClient().sendResponse(new RoomUnitCustomizationComposer(other, icons, prefix, decoration));
            }

            syncRoom(habbo);
        }, ROOM_SYNC_DELAY_MS);
    }
}
