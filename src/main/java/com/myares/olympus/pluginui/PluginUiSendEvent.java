package com.myares.olympus.pluginui;

import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.incoming.MessageHandler;

/*
 * A text from a client module to its plugin. No rate limit of its own: a dropped message could be
 * the one that says a key was released. The plugin decides what a message is worth.
 */
public class PluginUiSendEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Habbo habbo = this.client.getHabbo();
        if (habbo == null) return;

        String id = this.packet.readString();
        String text = this.packet.readString();

        if (text.length() > PluginUi.MAX_TEXT_CHARS) return;

        PluginUiModule module = PluginUiRegistry.find(id);

        if (module != null) {
            module.deliver(habbo, text);
        }
    }
}
