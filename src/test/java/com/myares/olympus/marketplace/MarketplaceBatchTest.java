package com.myares.olympus.marketplace;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;

public class MarketplaceBatchTest {
    @Test
    public void dropsDuplicateIdsKeepingOrder() {
        assertArrayEquals(new int[]{5, 3, 9}, MarketplaceBatch.limitIds(new int[]{5, 3, 5, 9, 3}, 10));
    }

    @Test
    public void stopsAtTheLimit() {
        assertArrayEquals(new int[]{1, 2}, MarketplaceBatch.limitIds(new int[]{1, 2, 3, 4}, 2));
    }

    @Test
    public void emptyInputStaysEmpty() {
        assertArrayEquals(new int[0], MarketplaceBatch.limitIds(new int[0], 5));
    }
}
