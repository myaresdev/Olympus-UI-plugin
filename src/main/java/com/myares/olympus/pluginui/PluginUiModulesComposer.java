package com.myares.olympus.pluginui;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/** The interfaces to run, sent after their files: when this arrives the client has everything. */
public class PluginUiModulesComposer extends MessageComposer {
    private final List<PluginUiModule> modules;

    PluginUiModulesComposer(List<PluginUiModule> modules) {
        this.modules = modules;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(PluginUi.MODULES);
        write(this.response, this.modules);

        return this.response;
    }

    static void write(ServerMessage message, List<PluginUiModule> modules) {
        message.appendInt(modules.size());

        for (PluginUiModule module : modules) {
            message.appendString(module.id);
            message.appendInt(module.api);
            message.appendString(module.entry);
            // the client runs a module only when it holds this many of its files
            message.appendInt(module.files.size());
        }
    }
}
