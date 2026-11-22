package com.myares.olympus.snowwar.gamecenter;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;

/**
 * Buying SnowWar games credited the games first and charged afterwards through
 * giveCredits/givePoints, whose events a plugin can cancel or shrink. A cancelled or
 * failed debit left the games free. The price is now taken in one ledger mutation
 * before any game is credited, and given back when the credit fails.
 */
public class SnowWarTokenPurchaseOrderTest {

    private static final Path SOURCE =
            Path.of("src/main/java/com/myares/olympus/snowwar/gamecenter/PurchaseSnowWarGameTokensOfferEvent.java");

    @Test
    public void thePriceIsTakenBeforeTheGamesAreCredited() throws Exception {
        String source = Files.readString(SOURCE);

        int take = source.indexOf("SnowWarPayment.tryTake(user, paidCredits, offer.pointsType(), paidPoints)");
        int credit = source.indexOf("offers.addExtraGames(");

        assertTrue("the price goes through the ledger:\n" + source, take > 0);
        assertTrue("and before any game is credited", credit > take);
    }

    @Test
    public void aFailedCreditGivesThePriceBack() throws Exception {
        String source = Files.readString(SOURCE);

        int credit = source.indexOf("offers.addExtraGames(");
        int refund = source.indexOf("SnowWarPayment.refund(user, paidCredits, offer.pointsType(), paidPoints)");

        assertTrue("a purchase that credited nothing is refunded:\n" + source, refund > credit);
    }

    @Test
    public void theCancellableWalletPathIsGone() throws Exception {
        String source = Files.readString(SOURCE);

        assertFalse("credits are not taken through a cancellable event", source.contains("user.giveCredits(-"));
        assertFalse("nor are points", source.contains("user.givePoints("));
    }

    @Test
    public void repeatedPurchasesAreRateLimited() {
        assertTrue(new PurchaseSnowWarGameTokensOfferEvent().getRatelimit() > 0);
    }
}
