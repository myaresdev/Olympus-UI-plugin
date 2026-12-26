package com.myares.olympus.inventory;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.gameclients.GameClient;
import com.eu.habbo.habbohotel.items.Item;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.messages.outgoing.generic.alerts.BubbleAlertComposer;
import com.eu.habbo.messages.outgoing.inventory.AddHabboItemComposer;
import com.eu.habbo.messages.outgoing.inventory.InventoryRefreshComposer;
import com.myares.olympus.db.SchemaSupport;
import com.myares.olympus.session.StandbyLogin;
import gnu.trove.map.hash.THashMap;
import gnu.trove.set.hash.THashSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Furni bought outside the hotel (RCON "givefurni") go straight into the inventory, unwrapped and
 * marked as new. The client only learns what is new from a packet, so a buyer who is not in the hotel
 * (offline, or signed in ahead by StandbyLogin) is told at the next login.
 */
public final class FurniDelivery {
    private static final Logger LOGGER = LoggerFactory.getLogger(FurniDelivery.class);

    public static final String RCON_KEY = "givefurni";
    public static final String TABLE = "olympus_furni_deliveries";
    public static final int MAX_AMOUNT = 100;

    static final String NOTICE = "furni.delivered";

    private FurniDelivery() {
    }

    public static void migrate() {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (SchemaSupport.tableExists(connection, TABLE)) return;

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("CREATE TABLE `" + TABLE + "` ("
                        + "`item_id` INT(11) NOT NULL, "
                        + "`user_id` INT(11) NOT NULL, "
                        + "PRIMARY KEY (`item_id`), "
                        + "KEY `user_id` (`user_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            }
            LOGGER.info("Olympus UI -> table {} created.", TABLE);
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not create " + TABLE, e);
        }
    }

    static boolean validAmount(int amount) {
        return amount >= 1 && amount <= MAX_AMOUNT;
    }

    /* The client resolves "furni" (product type and sprite id) to the icon and "message" to its own text. */
    static THashMap<String, String> notice(String type, int spriteId) {
        THashMap<String, String> keys = new THashMap<>();
        keys.put("display", "BUBBLE");
        keys.put("message", "catalog.purchase.done.bubble");
        keys.put("furni", type + ":" + spriteId);
        keys.put("linkUrl", "inventory/show/furni");
        return keys;
    }

    /** All or nothing: false leaves the user with none of the items, so the caller can safely ask again. */
    public static boolean give(int userId, Item baseItem, int amount) {
        THashSet<HabboItem> items = new THashSet<>();
        int[] ids = new int[amount];

        for (int i = 0; i < amount; i++) {
            HabboItem item = Emulator.getGameEnvironment().getItemManager().createItem(userId, baseItem, 0, 0, "");

            if (item == null) {
                for (HabboItem created : items) Emulator.getGameEnvironment().getItemManager().deleteItem(created);
                return false;
            }

            items.add(item);
            ids[i] = item.getId();
        }

        // Looked up after the rows exist: a login in between has already read them.
        Habbo habbo = Emulator.getGameServer().getGameClientManager().getHabbo(userId);
        GameClient client = habbo != null ? habbo.getClient() : null;

        if (client != null) {
            habbo.getInventory().getItemsComponent().addItems(items);
            client.sendResponse(new AddHabboItemComposer(ids, AddHabboItemComposer.AddHabboItemCategory.OWNED_FURNI));
            client.sendResponse(new InventoryRefreshComposer());
        }

        if (client != null && !StandbyLogin.isPending(habbo)) {
            client.sendResponse(new BubbleAlertComposer(NOTICE, notice(baseItem.getType().code, baseItem.getSpriteId())));
        } else {
            remember(userId, ids);
        }

        return true;
    }

    public static void onLogin(Habbo habbo) {
        if (habbo == null || habbo.getClient() == null) return;

        List<Integer> owned = new ArrayList<>();
        Item shown = null;

        for (int id : take(habbo.getHabboInfo().getId())) {
            HabboItem item = habbo.getInventory().getItemsComponent().getHabboItem(id);
            if (item == null) continue;

            owned.add(id);
            if (shown == null) shown = item.getBaseItem();
        }

        if (owned.isEmpty()) return;

        int[] ids = new int[owned.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = owned.get(i);

        habbo.getClient().sendResponse(new AddHabboItemComposer(ids, AddHabboItemComposer.AddHabboItemCategory.OWNED_FURNI));
        habbo.getClient().sendResponse(new BubbleAlertComposer(NOTICE, notice(shown.getType().code, shown.getSpriteId())));
    }

    private static void remember(int userId, int[] ids) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("INSERT IGNORE INTO `" + TABLE + "` (item_id, user_id) VALUES (?, ?)")) {
            for (int id : ids) {
                statement.setInt(1, id);
                statement.setInt(2, userId);
                statement.addBatch();
            }
            statement.executeBatch();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not record the furni delivered to user " + userId, e);
        }
    }

    private static List<Integer> take(int userId) {
        List<Integer> ids = new ArrayList<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement("SELECT item_id FROM `" + TABLE + "` WHERE user_id = ? ORDER BY item_id DESC")) {
                statement.setInt(1, userId);
                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) ids.add(set.getInt("item_id"));
                }
            }

            if (ids.isEmpty()) return ids;

            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM `" + TABLE + "` WHERE user_id = ?")) {
                statement.setInt(1, userId);
                statement.executeUpdate();
            }
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not read the furni delivered to user " + userId, e);
        }

        return ids;
    }
}
