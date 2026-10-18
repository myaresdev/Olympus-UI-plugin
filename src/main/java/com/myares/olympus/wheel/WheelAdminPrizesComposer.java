package com.myares.olympus.wheel;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/** Raw editable prize list for the in-client editor (value/amount/pointsType as stored). */
public final class WheelAdminPrizesComposer extends MessageComposer {
    private final List<WheelPrize> prizes;

    public WheelAdminPrizesComposer(List<WheelPrize> prizes) {
        this.prizes = prizes;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(WheelManager.WHEEL_ADMIN_PRIZES);
        this.response.appendInt(this.prizes.size());

        for (WheelPrize prize : this.prizes) {
            this.response.appendInt(prize.id);
            this.response.appendString(prize.type);
            this.response.appendString(prize.value);
            this.response.appendInt(prize.amount);
            this.response.appendInt(prize.pointsType);
            this.response.appendInt(prize.weight);
            this.response.appendString(prize.label);
        }

        return this.response;
    }
}
