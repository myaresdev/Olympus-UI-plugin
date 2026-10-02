package com.myares.olympus.marketplace;

import com.eu.habbo.habbohotel.catalog.marketplace.MarketPlace;
import com.eu.habbo.habbohotel.items.Item;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.habbohotel.users.HabboItem;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.catalog.marketplace.MarketplaceItemPostedComposer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Header 1551 (price, furniType, ids[]): list several identical items at one price. Arcturus has
 * no multi-copy offer, so each id becomes its own offer; the client sees one posted result.
 */
public class SellMultipleItemsEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(SellMultipleItemsEvent.class);

    /** Official result code for a batch bigger than the server accepts. */
    public static final int TOO_MANY_ITEMS = 9;

    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        if (!MarketPlace.MARKETPLACE_ENABLED) {
            this.client.sendResponse(new MarketplaceItemPostedComposer(MarketplaceItemPostedComposer.MARKETPLACE_DISABLED));
            return;
        }

        int price = this.packet.readInt();
        int furniType = this.packet.readInt();
        int count = this.packet.readInt();

        if (price < 0 || (furniType != 1 && furniType != 2) || count <= 0 || count > 1024) {
            this.client.sendResponse(new MarketplaceItemPostedComposer(MarketplaceItemPostedComposer.FAILED_TECHNICAL_ERROR));
            return;
        }

        int[] requested = new int[count];
        for (int i = 0; i < count; i++) requested[i] = this.packet.readInt();

        int max = MarketplaceBatch.maxItemsPerOffer();
        if (requested.length > max) {
            this.client.sendResponse(new MarketplaceItemPostedComposer(TOO_MANY_ITEMS));
            return;
        }

        Item baseItem = null;
        int posted = 0;
        for (int itemId : MarketplaceBatch.limitIds(requested, max)) {
            HabboItem item = habbo.getInventory().getItemsComponent().getHabboItem(itemId);
            if (item == null || !item.getBaseItem().allowMarketplace()) continue;

            if (baseItem == null) baseItem = item.getBaseItem();
            else if (baseItem != item.getBaseItem()) continue;

            if (MarketPlace.sellItem(this.client, item, price)) posted++;
        }

        if (posted == 0) {
            this.client.sendResponse(new MarketplaceItemPostedComposer(MarketplaceItemPostedComposer.FAILED_TECHNICAL_ERROR));
            return;
        }

        if (posted < requested.length) {
            LOGGER.info("Olympus UI -> {} listed {} of {} items in one marketplace offer", habbo.getHabboInfo().getUsername(), posted, requested.length);
        }
        this.client.sendResponse(new MarketplaceItemPostedComposer(MarketplaceItemPostedComposer.POST_SUCCESS));
    }
}
