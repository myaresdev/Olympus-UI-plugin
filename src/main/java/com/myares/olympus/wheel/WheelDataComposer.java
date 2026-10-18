package com.myares.olympus.wheel;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/** Spin balance + cost + the full prize list (one entry per slice). */
public final class WheelDataComposer extends MessageComposer {
    private final WheelUserState state;
    private final int spinCost;
    private final int spinCostType;
    private final List<WheelPrize> prizes;

    public WheelDataComposer(WheelUserState state, int spinCost, int spinCostType, List<WheelPrize> prizes) {
        this.state = state;
        this.spinCost = spinCost;
        this.spinCostType = spinCostType;
        this.prizes = prizes;
    }

    public static WheelDataComposer forUser(int userId) {
        WheelManager wheel = WheelManager.get();
        return new WheelDataComposer(wheel.getUserState(userId), wheel.getSpinCost(), wheel.getSpinCostType(), wheel.getPrizes());
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(WheelManager.WHEEL_DATA);
        this.response.appendInt(this.state.freeSpins);
        this.response.appendInt(this.state.extraSpins);
        this.response.appendInt(this.spinCost);
        this.response.appendInt(this.spinCostType);
        this.response.appendInt(this.prizes.size());

        for (WheelPrize prize : this.prizes) {
            this.response.appendInt(prize.id);
            this.response.appendString(prize.type);
            this.response.appendInt(prize.spriteId);
            this.response.appendString(prize.badgeCode());
            this.response.appendInt(prize.amount);
            this.response.appendInt(prize.pointsType);
            this.response.appendString(prize.label);
        }

        return this.response;
    }
}
