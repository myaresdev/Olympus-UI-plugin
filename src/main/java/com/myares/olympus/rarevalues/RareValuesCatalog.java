package com.myares.olympus.rarevalues;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.catalog.CatalogItem;
import com.eu.habbo.habbohotel.catalog.CatalogPage;
import com.eu.habbo.habbohotel.items.FurnitureType;
import com.eu.habbo.habbohotel.items.Item;
import gnu.trove.map.hash.TIntObjectHashMap;

/**
 * Catalog value of every furni sold alone for diamonds, keyed by sprite id. Same rule as
 * Polaris' CatalogManager.loadFurnitureValues: the client shows it in the furni infostand and
 * in the "Valori dei Rari" window. Rebuilt lazily so :update_catalog is picked up without a
 * restart.
 */
public final class RareValuesCatalog {
    public static final int REQUEST_RARE_VALUES = 9300;
    public static final int RARE_VALUES = 9400;

    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;

    private static volatile TIntObjectHashMap<int[]> cache;
    private static volatile long builtAt;

    private RareValuesCatalog() {
    }

    /* int[] = { credits, points, pointsType } */
    public static TIntObjectHashMap<int[]> values() {
        TIntObjectHashMap<int[]> current = cache;

        if (current != null && System.currentTimeMillis() - builtAt < CACHE_TTL_MS) return current;

        synchronized (RareValuesCatalog.class) {
            if (cache != null && System.currentTimeMillis() - builtAt < CACHE_TTL_MS) return cache;

            cache = build();
            builtAt = System.currentTimeMillis();
            return cache;
        }
    }

    private static TIntObjectHashMap<int[]> build() {
        TIntObjectHashMap<int[]> values = new TIntObjectHashMap<>();
        int diamondType = Emulator.getConfig().getInt("seasonal.currency.diamond", 5);

        for (CatalogPage page : Emulator.getGameEnvironment().getCatalogManager().catalogPages.valueCollection()) {
            for (CatalogItem catalogItem : page.getCatalogItems().valueCollection()) {
                if (catalogItem.getAmount() != 1) continue;
                if (catalogItem.getPoints() <= 0 || catalogItem.getPointsType() != diamondType) continue;
                if (catalogItem.getBaseItems().size() != 1) continue;

                for (Item item : catalogItem.getBaseItems()) {
                    FurnitureType type = item.getType();

                    if (type != FurnitureType.FLOOR && type != FurnitureType.WALL) continue;

                    int spriteId = item.getSpriteId();

                    if (spriteId > 0 && !values.containsKey(spriteId)) {
                        values.put(spriteId, new int[] {catalogItem.getCredits(), catalogItem.getPoints(), catalogItem.getPointsType()});
                    }
                }
            }
        }

        return values;
    }
}
