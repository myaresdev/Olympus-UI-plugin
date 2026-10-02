package com.myares.olympus.friends;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.OlympusUiPlugin;

/** Header 4086 (Nitro CONSOLE_READ_RECEIPT): int readerId. */
public class ConsoleReadReceiptComposer extends MessageComposer {
    private final int readerId;

    public ConsoleReadReceiptComposer(int readerId) {
        this.readerId = readerId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(OlympusUiPlugin.CONSOLE_READ_RECEIPT);
        this.response.appendInt(this.readerId);

        return this.response;
    }
}
