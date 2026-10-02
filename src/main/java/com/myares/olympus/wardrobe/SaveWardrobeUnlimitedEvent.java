package com.myares.olympus.wardrobe;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboGender;
import com.eu.habbo.habbohotel.users.inventory.WardrobeComponent;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.plugin.events.users.UserSavedWardrobeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * Stock SaveWardrobeEvent caps the wardrobe at slots 0-8 and ignores an empty
 * look. Here any slot >= 1 is accepted, and an empty look deletes the slot, so
 * the client can keep an open-ended list of outfits with the stock packet.
 */
public class SaveWardrobeUnlimitedEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(SaveWardrobeUnlimitedEvent.class);

    @Override
    public void handle() throws Exception {
        final int slotId = this.packet.readInt();
        final String look = this.packet.readString();
        final String gender = this.packet.readString();

        if (slotId < 1) return;
        if (!gender.equals("M") && !gender.equals("F")) return;

        Habbo habbo = this.client.getHabbo();
        WardrobeComponent wardrobe = habbo.getInventory().getWardrobeComponent();
        int userId = habbo.getHabboInfo().getId();

        if (look.isEmpty()) {
            if (wardrobe.getLooks().remove(slotId) != null) {
                Emulator.getThreading().run(() -> deleteSlot(userId, slotId));
            }

            return;
        }

        HabboGender habboGender = HabboGender.valueOf(gender);
        WardrobeComponent.WardrobeItem item = wardrobe.getLooks().get(slotId);
        boolean isNew = (item == null);

        if (isNew) {
            item = wardrobe.createLook(habbo, slotId, look);
            wardrobe.getLooks().put(slotId, item);
        }

        item.setLook(look);
        item.setGender(habboGender);

        Emulator.getPluginManager().fireEvent(new UserSavedWardrobeEvent(habbo, item));

        final boolean insert = isNew;
        Emulator.getThreading().run(() -> storeSlot(userId, slotId, look, habboGender.name(), insert));
    }

    private static void storeSlot(int userId, int slotId, String look, String gender, boolean insert) {
        String sql = insert
                ? "INSERT INTO users_wardrobe (slot_id, look, user_id, gender) VALUES (?, ?, ?, ?)"
                : "UPDATE users_wardrobe SET look = ?, gender = ? WHERE slot_id = ? AND user_id = ?";

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (insert) {
                statement.setInt(1, slotId);
                statement.setString(2, look);
                statement.setInt(3, userId);
                statement.setString(4, gender);
            } else {
                statement.setString(1, look);
                statement.setString(2, gender);
                statement.setInt(3, slotId);
                statement.setInt(4, userId);
            }

            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not store wardrobe slot {} of user {}", slotId, userId, e);
        }
    }

    private static void deleteSlot(int userId, int slotId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM users_wardrobe WHERE user_id = ? AND slot_id = ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, slotId);
            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Olympus UI -> could not delete wardrobe slot {} of user {}", slotId, userId, e);
        }
    }
}
