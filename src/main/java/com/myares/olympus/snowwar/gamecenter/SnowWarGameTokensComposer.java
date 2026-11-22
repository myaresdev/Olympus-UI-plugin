/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.gamecenter;

import java.util.List;
import com.myares.olympus.snowwar.SnowWarTokenOfferRepository;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

/**
 * AIR SnowWarGameTokensMessageEvent (3419): the "get more games" offers, keyed
 * by their localization id (GET_SNOWWAR_TOKENS, ..2, ..3).
 */
public class SnowWarGameTokensComposer extends MessageComposer {

    private final List<SnowWarTokenOfferRepository.Offer> offers;

    public SnowWarGameTokensComposer(List<SnowWarTokenOfferRepository.Offer> offers) {
        this.offers = offers;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowWarGameTokensComposer);
        this.response.appendInt(this.offers.size());
        for (SnowWarTokenOfferRepository.Offer offer : this.offers) {
            this.response.appendInt(offer.offerId());
            this.response.appendString(offer.localizationId());
            this.response.appendInt(offer.priceInCredits());
            this.response.appendInt(offer.priceInPoints());
            this.response.appendInt(offer.pointsType());
        }
        return this.response;
    }
}
