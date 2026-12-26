package com.myares.olympus.session;

import com.eu.habbo.messages.NoAuthMessage;
import com.eu.habbo.messages.incoming.handshake.SecureLoginEvent;

/** On a socket signed in by PrepareLoginEvent the ticket only takes the session online. */
@NoAuthMessage
public class StandbySecureLoginEvent extends SecureLoginEvent {
    @Override
    public void handle() throws Exception {
        // Handlers may run on several threads: the two halves of a login must not interleave.
        synchronized (this.client) {
            if (StandbyLogin.takePending(this.client.getChannel())) {
                StandbyLogin.goOnline(this.client);
                return;
            }

            super.handle();
        }
    }
}
