package com.myares.olympus.snowwar.gamecenter;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Buying SnowWar games credited the games first and charged afterwards, so a cancelled or
 * failed debit left the games free. The price is now taken before any game is credited, and
 * given back when the credit fails.
 */
public class SnowWarTokenPurchaseOrderTest {
    private static boolean settle(List<String> steps, boolean paid, boolean credited) {
        return SnowWarPayment.settle(
                () -> {
                    steps.add("take");
                    return paid;
                },
                () -> {
                    steps.add("credit");
                    return credited;
                },
                () -> steps.add("refund"));
    }

    @Test
    public void thePriceIsTakenBeforeTheGamesAreCredited() {
        List<String> steps = new ArrayList<>();

        assertTrue(settle(steps, true, true));
        assertEquals(Arrays.asList("take", "credit"), steps);
    }

    @Test
    public void nothingIsCreditedWhenThePriceCannotBeTaken() {
        List<String> steps = new ArrayList<>();

        assertFalse(settle(steps, false, true));
        assertEquals(Collections.singletonList("take"), steps);
    }

    @Test
    public void aFailedCreditGivesThePriceBack() {
        List<String> steps = new ArrayList<>();

        assertFalse(settle(steps, true, false));
        assertEquals(Arrays.asList("take", "credit", "refund"), steps);
    }

    @Test
    public void repeatedPurchasesAreRateLimited() {
        assertTrue(new PurchaseSnowWarGameTokensOfferEvent().getRatelimit() > 0);
    }
}
