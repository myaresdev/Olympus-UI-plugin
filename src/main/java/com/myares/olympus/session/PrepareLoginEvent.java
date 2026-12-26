package com.myares.olympus.session;

import com.eu.habbo.Emulator;
import com.eu.habbo.messages.NoAuthMessage;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.eu.habbo.plugin.events.emulator.SSOAuthenticationEvent;

/** The ticket of a socket opened ahead of the visit: see StandbyLogin. */
@NoAuthMessage
public class PrepareLoginEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        if (!this.client.getChannel().isOpen() || !Emulator.isReady) return;

        if (Emulator.getConfig().getBoolean("encryption.forced", false) && Emulator.getCrypto().isEnabled() && !this.client.isHandshakeFinished()) {
            Emulator.getGameServer().getGameClientManager().disposeClient(this.client);
            return;
        }

        String sso = this.packet.readString().replace(" ", "");
        if (sso.isEmpty()) return;

        if (Emulator.getPluginManager().fireEvent(new SSOAuthenticationEvent(sso)).isCancelled()) {
            Emulator.getGameServer().getGameClientManager().disposeClient(this.client);
            return;
        }

        synchronized (this.client) {
            if (this.client.getHabbo() != null) return;

            StandbyLogin.prepare(this.client, sso);
        }
    }
}
