package com.myares.olympus.wordfilter;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

/** Header 3333: result code (0 failed, 1 added, 3 removed) then the word it refers to. */
public class ModifyCustomFilterResultComposer extends MessageComposer {
    private final int result;
    private final String word;

    public ModifyCustomFilterResultComposer(int result, String word) {
        this.result = result;
        this.word = word;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(UserWordFilter.MODIFY_CUSTOM_FILTER_RESULT);
        this.response.appendInt(this.result);
        this.response.appendString(this.word);
        return this.response;
    }
}
