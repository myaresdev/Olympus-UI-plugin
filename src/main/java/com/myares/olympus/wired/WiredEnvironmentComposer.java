package com.myares.olympus.wired;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

import java.util.Collections;
import java.util.List;

/**
 * Official {@code WiredEnvironment} (347), sent on room entry: whether the room has a wired reacting to
 * clicks on users and which achievements its wireds can progress. The emulator has neither trigger nor
 * effect, so both are empty today; the client still gets a well-formed packet to read them from.
 */
public class WiredEnvironmentComposer extends MessageComposer {
    public static final int WIRED_ENVIRONMENT = 347;

    private final boolean hasClickUserWired;
    private final List<String> enabledAchievements;

    /** What the emulator can offer today: no click-user trigger, no achievement wireds. */
    public WiredEnvironmentComposer() {
        this(false, Collections.<String>emptyList());
    }

    public WiredEnvironmentComposer(boolean hasClickUserWired, List<String> enabledAchievements) {
        this.hasClickUserWired = hasClickUserWired;
        this.enabledAchievements = enabledAchievements;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(WIRED_ENVIRONMENT);
        this.response.appendBoolean(this.hasClickUserWired);
        this.response.appendInt(this.enabledAchievements.size());
        for (String achievement : this.enabledAchievements) {
            this.response.appendString(achievement);
        }
        return this.response;
    }
}
