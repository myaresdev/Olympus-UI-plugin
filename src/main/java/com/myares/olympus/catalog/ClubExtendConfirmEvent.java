package com.myares.olympus.catalog;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.catalog.ClubOffer;
import com.eu.habbo.habbohotel.users.subscriptions.Subscription;
import com.eu.habbo.habbohotel.users.subscriptions.SubscriptionHabboClub;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.messages.outgoing.unknown.ExtendClubMessageComposer;

import java.util.Comparator;

/**
 * Official {@code HabboClubExtendConfirm} (352, no payload): the client is about to buy club time while
 * a subscription is running and asks what it is extending. The stock 2462 handler only answers when a
 * discount deal applies; this always answers {@code ExtendClub} (3964) with the deal when it is valid,
 * otherwise with the shortest regular offer, so the client can show the days left before the purchase.
 */
public class ClubExtendConfirmEvent extends MessageHandler {
    public static final int HABBO_CLUB_EXTEND_CONFIRM = 352;

    @Override
    public void handle() throws Exception {
        Subscription subscription = this.client.getHabbo().getHabboStats().getSubscription(SubscriptionHabboClub.HABBO_CLUB);
        int days = daysRemaining(subscription == null ? 0 : subscription.getRemaining());

        boolean discount = days > 0 && SubscriptionHabboClub.DISCOUNT_ENABLED && days <= SubscriptionHabboClub.DISCOUNT_DAYS_BEFORE_END;
        ClubOffer deal = discount
                ? Emulator.getGameEnvironment().getCatalogManager().clubOffers.values().stream().filter(ClubOffer::isDeal).findAny().orElse(null)
                : null;

        ClubOffer regular = Emulator.getGameEnvironment().getCatalogManager().getClubOffers().stream()
                .filter(offer -> deal == null || offer.getDays() == deal.getDays())
                .min(Comparator.comparingInt(ClubOffer::getDays))
                .orElse(null);

        if (regular == null) return;

        ClubOffer offer = deal != null ? deal : regular;
        this.client.sendResponse(new ExtendClubMessageComposer(this.client.getHabbo(), offer, regular.getCredits(), regular.getPoints(), regular.getPointsType(), days));
    }

    /** Same rounding as the stock discount handler: a running subscription never reports zero days. */
    static int daysRemaining(int secondsRemaining) {
        if (secondsRemaining <= 0) return 0;
        int days = (int) Math.floor(secondsRemaining / 86400.0);
        return days < 1 ? 1 : days;
    }
}
