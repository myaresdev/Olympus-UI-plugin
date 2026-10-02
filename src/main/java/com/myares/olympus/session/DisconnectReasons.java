package com.myares.olympus.session;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.eu.habbo.messages.outgoing.generic.alerts.GenericAlertComposer;

/**
 * Where Arcturus ends a session on purpose. Ban and shutdown have events; the clone kick in
 * HabboManager.loadHabbo has none, but it alerts "loggedin.elsewhere" on the old client right before
 * disposing it, so that alert is the signal.
 */
public final class DisconnectReasons {
    private DisconnectReasons() {
    }

    public static void send(Habbo habbo, int reason) {
        if (habbo == null || habbo.getClient() == null) return;

        habbo.getClient().sendResponse(new DisconnectReasonComposer(reason));
    }

    public static void sendToEveryone(int reason) {
        for (Habbo habbo : Emulator.getGameEnvironment().getHabboManager().getOnlineHabbos().values()) {
            send(habbo, reason);
        }
    }

    public static boolean isConcurrentLoginAlert(MessageComposer composer) {
        if (!(composer instanceof GenericAlertComposer)) return false;

        String elsewhere = Emulator.getTexts().getValue("loggedin.elsewhere");
        return elsewhere != null && !elsewhere.isEmpty() && elsewhere.equals(((GenericAlertComposer) composer).getMessage());
    }
}
