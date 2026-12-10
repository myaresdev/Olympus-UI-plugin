package com.myares.olympus.pluginui;

import com.eu.habbo.messages.incoming.MessageHandler;

import java.util.List;

/*
 * The client asks once per login. With no plugin declaring an interface the answer is an empty list.
 * The answer is every declared file again, megabytes at worst: a client that keeps asking gets one
 * every ten seconds. The limit is per connection, so a client that reconnects is answered at once.
 */
public class PluginUiRequestEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 10000;
    }

    @Override
    public void handle() throws Exception {
        if (this.client.getHabbo() == null) return;

        List<PluginUiModule> modules = PluginUiRegistry.modules();

        for (PluginUiModule module : modules) {
            for (PluginUiModule.File file : module.files) {
                this.client.sendResponse(new PluginUiFileComposer(module.id, file));
            }
        }

        this.client.sendResponse(new PluginUiModulesComposer(modules));
    }
}
