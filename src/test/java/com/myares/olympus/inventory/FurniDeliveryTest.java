package com.myares.olympus.inventory;

import gnu.trove.map.hash.THashMap;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FurniDeliveryTest {
    @Test
    public void theNoticeIsABubbleThatNamesTheFurniAndOpensTheInventory() {
        THashMap<String, String> keys = FurniDelivery.notice("S", 3187);

        assertEquals("BUBBLE", keys.get("display"));
        assertEquals("S:3187", keys.get("furni"));
        assertEquals("inventory/show/furni", keys.get("linkUrl"));
        assertEquals("catalog.purchase.done.bubble", keys.get("message"));
    }

    @Test
    public void oneCommandGivesBetweenOneAndTheMaximum() {
        assertFalse(FurniDelivery.validAmount(0));
        assertTrue(FurniDelivery.validAmount(1));
        assertTrue(FurniDelivery.validAmount(FurniDelivery.MAX_AMOUNT));
        assertFalse(FurniDelivery.validAmount(FurniDelivery.MAX_AMOUNT + 1));
    }
}
