package com.myares.olympus.emustats;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/* The statistics window polls this every 2.5 s while open. */
public class EmuStatsRequestEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        this.client.sendResponse(new EmuStatsDataComposer(habbo.hasPermission(EmuStats.PERMISSION) ? EmuStatsCollector.collect() : null));
    }
}
