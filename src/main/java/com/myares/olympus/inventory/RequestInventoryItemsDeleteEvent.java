package com.myares.olympus.inventory;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.items.Item;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.habbohotel.users.inventory.ItemsComponent;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.inventory.InventoryRefreshComposer;
import com.eu.habbo.messages.outgoing.inventory.RemoveHabboItemComposer;
import com.eu.habbo.threading.runnables.QueryDeleteHabboItems;
import gnu.trove.map.TIntObjectMap;
import gnu.trove.map.hash.TIntObjectHashMap;

/**
 * Header 10018 (DeleteItemMessageComposer) has no handler in Arcturus 3.5.5: the
 * bin in the inventory sent a packet nobody answered. Same contract as Polaris'
 * RequestInventoryItemsDelete: one item id plus how many copies of that base
 * item to drop from the inventory.
 */
public class RequestInventoryItemsDeleteEvent extends MessageHandler {
    private static final int MAX_DELETE_AMOUNT = 1000;

    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        int itemId = this.packet.readInt();
        int amount = this.packet.readInt();

        if (amount <= 0 || amount > MAX_DELETE_AMOUNT)
            return;

        Habbo habbo = this.client.getHabbo();

        if (habbo == null)
            return;

        ItemsComponent items = habbo.getInventory().getItemsComponent();
        HabboItem habboItem = items.getHabboItem(itemId);

        if (habboItem == null)
            return;

        Item baseItem = habboItem.getBaseItem();

        if (baseItem == null || countOwned(items, baseItem) < amount)
            return;

        TIntObjectMap<HabboItem> toRemove = new TIntObjectHashMap<>();

        for (int i = 0; i < amount; i++) {
            HabboItem removed = items.getAndRemoveHabboItem(baseItem);

            if (removed != null)
                toRemove.put(removed.getId(), removed);
        }

        for (HabboItem removed : toRemove.valueCollection()) {
            this.client.sendResponse(new RemoveHabboItemComposer(removed.getGiftAdjustedId()));
        }

        this.client.sendResponse(new InventoryRefreshComposer());
        Emulator.getThreading().run(new QueryDeleteHabboItems(toRemove));
    }

    private static int countOwned(ItemsComponent items, Item baseItem) {
        int count = 0;

        for (HabboItem owned : items.getItemsAsValueCollection()) {
            if (owned.getBaseItem().getId() == baseItem.getId())
                count++;
        }

        return count;
    }
}
