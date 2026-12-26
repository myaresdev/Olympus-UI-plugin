package com.myares.olympus.session;

import com.eu.habbo.messages.incoming.handshake.UsernameEvent;

/** The request that counts a login: on a socket signed in by PrepareLoginEvent it waits for the visit. */
public class StandbyUsernameEvent extends UsernameEvent {
    @Override
    public void handle() throws Exception {
        synchronized (this.client) {
            if (StandbyLogin.holdLoginCount(this.client.getChannel())) return;
        }

        super.handle();
    }
}
