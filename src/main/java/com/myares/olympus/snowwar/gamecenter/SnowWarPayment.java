package com.myares.olympus.snowwar.gamecenter;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.outgoing.users.UserCreditsComposer;
import com.eu.habbo.messages.outgoing.users.UserPointsComposer;

import java.util.function.BooleanSupplier;

/**
 * Takes and gives back the price of a game token offer straight on the balance, so no
 * plugin event can cancel or shrink the debit after the games have been promised.
 */
final class SnowWarPayment {
    private SnowWarPayment() {
    }

    /** Pays first, delivers second and gives the price back when the delivery fails. */
    static boolean settle(BooleanSupplier takePrice, BooleanSupplier deliver, Runnable refund) {
        if (!takePrice.getAsBoolean()) return false;
        if (deliver.getAsBoolean()) return true;

        refund.run();
        return false;
    }

    static boolean tryTake(Habbo habbo, int credits, int pointsType, int points) {
        if (credits < 0 || points < 0) return false;

        synchronized (habbo.getHabboInfo()) {
            if (habbo.getHabboInfo().getCredits() < credits) return false;
            if (points > 0 && habbo.getHabboInfo().getCurrencyAmount(pointsType) < points) return false;

            move(habbo, -credits, pointsType, -points);
        }
        return true;
    }

    static void refund(Habbo habbo, int credits, int pointsType, int points) {
        synchronized (habbo.getHabboInfo()) {
            move(habbo, credits, pointsType, points);
        }
    }

    private static void move(Habbo habbo, int credits, int pointsType, int points) {
        if (credits != 0) {
            habbo.getHabboInfo().addCredits(credits);
            if (habbo.getClient() != null) habbo.getClient().sendResponse(new UserCreditsComposer(habbo));
        }
        if (points != 0) {
            habbo.getHabboInfo().addCurrencyAmount(pointsType, points);
            if (habbo.getClient() != null) {
                habbo.getClient().sendResponse(
                        new UserPointsComposer(habbo.getHabboInfo().getCurrencyAmount(pointsType), points, pointsType));
            }
        }
    }
}
