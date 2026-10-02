package com.myares.olympus.rooms.walktile;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.items.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * The Builders Tool avatar height rides on Arcturus' native tile_walkmagic interaction: a hidden
 * floor item whose Z is the height the avatar walks at on that tile. The items_base row is created
 * here and pushed into the ItemManager cache, because install() runs after loadItems().
 */
public final class WalkTileMigration {
    private static final Logger LOGGER = LoggerFactory.getLogger(WalkTileMigration.class);

    static final String ITEM_NAME = "olympus_walk_tile";
    /* No furnidata entry on purpose: the client skips floor items it cannot resolve. */
    static final int SPRITE_ID = 99900;

    private WalkTileMigration() {
    }

    public static void run() {
        Item base = baseItem();
        if (base != null) dropStrays(base);
    }

    /* A walk tile only exists inside a room: anything that ended up in an inventory is a leftover. */
    private static void dropStrays(Item base) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM items WHERE item_id = ? AND room_id = 0")) {
            statement.setInt(1, base.getId());
            int removed = statement.executeUpdate();
            if (removed > 0) LOGGER.info("Olympus UI -> {} stray walk tiles removed from inventories.", removed);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not remove stray walk tiles", e);
        }
    }

    /* Cached base item, created on first use. Null only when the database is unreachable. */
    public static Item baseItem() {
        Item cached = Emulator.getGameEnvironment().getItemManager().getItem(ITEM_NAME);
        if (cached != null) return cached;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (!rowExists(connection)) insertRow(connection);

            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM items_base WHERE item_name = ?")) {
                statement.setString(1, ITEM_NAME);
                try (ResultSet set = statement.executeQuery()) {
                    if (!set.next()) return null;

                    Item item = new Item(set);
                    Emulator.getGameEnvironment().getItemManager().getItems().put(item.getId(), item);
                    LOGGER.info("Olympus UI -> base item {} (id {}) loaded.", ITEM_NAME, item.getId());
                    return item;
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not prepare the walk tile base item", e);
            return null;
        }
    }

    private static boolean rowExists(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM items_base WHERE item_name = ?")) {
            statement.setString(1, ITEM_NAME);
            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        }
    }

    private static void insertRow(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO items_base (sprite_id, public_name, item_name, type, width, length, stack_height,"
                        + " allow_stack, allow_sit, allow_lay, allow_walk, allow_gift, allow_trade, allow_recycle,"
                        + " allow_marketplace_sell, allow_inventory_stack, interaction_type, interaction_modes_count)"
                        + " VALUES (?, 'Altezza Avatar', ?, 's', 1, 1, 0.00, 1, 0, 0, 1, 0, 0, 0, 0, 0, 'tile_walkmagic', 1)")) {
            statement.setInt(1, SPRITE_ID);
            statement.setString(2, ITEM_NAME);
            statement.executeUpdate();
        }
        LOGGER.info("Olympus UI -> items_base row {} created.", ITEM_NAME);
    }
}
