package com.myares.olympus.wheel;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

public final class WheelRecentWinsComposer extends MessageComposer {
    private final List<WheelRecentWin> wins;

    public WheelRecentWinsComposer(List<WheelRecentWin> wins) {
        this.wins = wins;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(WheelManager.WHEEL_RECENT_WINS);
        this.response.appendInt(this.wins.size());

        for (WheelRecentWin win : this.wins) {
            this.response.appendString(win.username);
            this.response.appendString(win.look);
            this.response.appendString(win.prizeLabel);
        }

        return this.response;
    }
}
