package com.myares.olympus.wordfilter;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.List;

/** Header 3883: the word count followed by the words. */
public class CustomFilterResultComposer extends MessageComposer {
    private final List<String> words;

    public CustomFilterResultComposer(List<String> words) {
        this.words = words;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(UserWordFilter.CUSTOM_FILTER_RESULT);
        this.response.appendInt(this.words.size());
        for (String word : this.words) {
            this.response.appendString(word);
        }
        return this.response;
    }
}
