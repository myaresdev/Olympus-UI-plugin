package com.myares.olympus.commands;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.commands.Command;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.OlympusUiPlugin;

import java.util.List;

/**
 * The commands this user's rank may run, for the ":" popover of the chat bar.
 * Same source of truth as the :commands alert (rank permissions), so the list
 * never advertises a command the emulator would refuse.
 */
public class AvailableCommandsComposer extends MessageComposer {
    private static final String DESCRIPTION_PREFIX = "commands.description.";

    private final Habbo habbo;

    public AvailableCommandsComposer(Habbo habbo) {
        this.habbo = habbo;
    }

    @Override
    protected ServerMessage composeInternal() {
        List<Command> commands = Emulator.getGameEnvironment().getCommandHandler()
                .getCommandsForRank(this.habbo.getHabboInfo().getRank().getId());

        this.response.init(OlympusUiPlugin.AVAILABLE_COMMANDS);
        this.response.appendInt(commands.size());

        for (Command command : commands) {
            String key = command.keys.length > 0 ? command.keys[0] : command.permission;
            this.response.appendString(key);
            this.response.appendString(describe(command, Emulator.getTexts().getValue(DESCRIPTION_PREFIX + command.permission, "")));
        }

        return this.response;
    }

    /* Most emulator_texts descriptions are usage strings (":empty <username>"):
       the popover already shows the key, so only the argument hint is kept. */
    static String describe(Command command, String text) {
        String description = text.trim();

        for (String alias : command.keys) {
            String usage = ":" + alias;

            if (description.regionMatches(true, 0, usage, 0, usage.length())) {
                return description.substring(usage.length()).trim();
            }
        }

        return description;
    }
}
