package com.myares.olympus.pluginui;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/** One file of a plugin's interface, base64 in pieces a packet string can hold. */
public class PluginUiFileComposer extends MessageComposer {
    private final String moduleId;
    private final PluginUiModule.File file;

    PluginUiFileComposer(String moduleId, PluginUiModule.File file) {
        this.moduleId = moduleId;
        this.file = file;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(PluginUi.FILE);
        write(this.response, this.moduleId, this.file);

        return this.response;
    }

    static void write(ServerMessage message, String moduleId, PluginUiModule.File file) {
        message.appendString(moduleId);
        message.appendString(file.name);
        message.appendString(file.contentType);
        message.appendInt(file.chunks.size());

        for (String chunk : file.chunks) {
            message.appendString(chunk);
        }
    }
}
