package com.myares.olympus.nickicons;

import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PrefixPricingTest {
    private static PrefixPricing pricing(int credits, int points, int pointsType, int fontCredits, int fontPoints, int fontPointsType) {
        return new PrefixPricing(15, 60, 1, credits, points, pointsType, fontCredits, fontPoints, fontPointsType);
    }

    @Test
    public void chargesOnlyTheBasePriceWithoutAFont() {
        PrefixPricing.Cost cost = pricing(10, 500, 0, 5, 250, 0).cost(false);

        assertEquals(10, cost.credits);
        assertEquals(Collections.singletonMap(0, 500), cost.points);
    }

    @Test
    public void addsTheFontPriceInTheSameCurrency() {
        PrefixPricing.Cost cost = pricing(10, 500, 0, 5, 250, 0).cost(true);

        assertEquals(15, cost.credits);
        assertEquals(Collections.singletonMap(0, 750), cost.points);
    }

    @Test
    public void keepsTwoCurrenciesApart() {
        PrefixPricing.Cost cost = pricing(0, 500, 0, 0, 20, 5).cost(true);

        assertEquals(2, cost.points.size());
        assertEquals(Integer.valueOf(500), cost.points.get(0));
        assertEquals(Integer.valueOf(20), cost.points.get(5));
        assertEquals(500, cost.shownPoints());
        assertEquals(0, cost.shownPointsType());
    }

    @Test
    public void aFreePrefixCostsNothing() {
        PrefixPricing.Cost cost = pricing(0, 0, 0, 0, 0, 0).cost(true);

        assertEquals(0, cost.credits);
        assertTrue(cost.points.isEmpty());
        assertEquals(0, cost.shownPoints());
    }

    @Test
    public void clampsTheLimitsAndIgnoresNegativePrices() {
        PrefixPricing pricing = new PrefixPricing(500, -3, 1, -10, -20, 0, -1, -2, 0);

        assertEquals(PrefixRules.MAX_TEXT_LENGTH, pricing.maxLength);
        assertEquals(0, pricing.maxOwned);
        assertEquals(0, pricing.credits);
        assertEquals(0, pricing.points);
        assertEquals(0, pricing.fontCredits);
        assertEquals(0, pricing.fontPoints);
        assertEquals(1, new PrefixPricing(0, 60, 1, 0, 0, 0, 0, 0, 0).maxLength);
    }

    @Test
    public void aCatalogRowPricesInPointsOrInCredits() {
        PrefixPricing.Cost points = PrefixPricing.Cost.of(600, 0);
        assertEquals(0, points.credits);
        assertEquals(Collections.singletonMap(0, 600), points.points);
        assertEquals(600, points.shownPoints());
        assertEquals(0, points.shownPointsType());

        PrefixPricing.Cost credits = PrefixPricing.Cost.of(40, NickIcons.POINTS_TYPE_CREDITS);
        assertEquals(40, credits.credits);
        assertTrue(credits.points.isEmpty());
        assertEquals(40, credits.shownPoints());
        assertEquals(NickIcons.POINTS_TYPE_CREDITS, credits.shownPointsType());

        PrefixPricing.Cost free = PrefixPricing.Cost.of(0, 0);
        assertEquals(0, free.credits);
        assertTrue(free.points.isEmpty());
    }

    @Test
    public void seedsEveryKeyItReads() {
        assertEquals(10, PrefixPricing.DEFAULTS.length);
        for (String[] setting : PrefixPricing.DEFAULTS) {
            assertTrue(setting[0], setting[0].startsWith("olympus.prefix."));
        }
    }
}
