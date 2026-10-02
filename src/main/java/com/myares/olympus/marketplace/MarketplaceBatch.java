package com.myares.olympus.marketplace;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.catalog.marketplace.MarketPlace;
import com.eu.habbo.habbohotel.catalog.marketplace.MarketPlaceOffer;
import com.eu.habbo.habbohotel.catalog.marketplace.MarketPlaceState;
import com.eu.habbo.habbohotel.users.Habbo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Batch operations on the own marketplace offers, built on the stock {@link MarketPlace} so every
 * step keeps the Arcturus bookkeeping (plugin events, offer cache, inventory refresh) intact.
 */
public final class MarketplaceBatch {
    public static final int CANCEL_ALL_OFFERS = 1228;
    public static final int CLEAR_OWN_HISTORY = 2058;
    public static final int SELL_MULTIPLE_ITEMS = 1551;

    public static final int CANCEL_ALL_RESULT = 1949;
    public static final int CLEAR_OWN_HISTORY_RESULT = 175;

    private MarketplaceBatch() {
    }

    /** Pulls back every offer in {@code state}; returns the ids that actually left the list. */
    public static List<Integer> takeBackAll(Habbo habbo, MarketPlaceState state) {
        List<MarketPlaceOffer> targets = new ArrayList<>();
        synchronized (habbo.getInventory()) {
            for (MarketPlaceOffer offer : habbo.getInventory().getMarketplaceItems()) {
                if (offer.getState() == state) targets.add(offer);
            }
        }

        List<Integer> removed = new ArrayList<>(targets.size());
        for (MarketPlaceOffer offer : targets) {
            MarketPlace.takeBackItem(habbo, offer.getOfferId());
            if (!habbo.getInventory().getMarketplaceItems().contains(offer)) removed.add(offer.getOfferId());
        }
        return removed;
    }

    public static int maxItemsPerOffer() {
        return Math.max(1, Emulator.getConfig().getInt("olympus.marketplace.multi_offer.max", 250));
    }

    /** Drops duplicates, keeps the first {@code max} ids in the order they came. */
    public static int[] limitIds(int[] ids, int max) {
        Set<Integer> unique = new LinkedHashSet<>();
        for (int id : ids) {
            if (unique.size() >= max) break;
            unique.add(id);
        }
        int[] result = new int[unique.size()];
        int i = 0;
        for (int id : unique) result[i++] = id;
        return result;
    }
}
