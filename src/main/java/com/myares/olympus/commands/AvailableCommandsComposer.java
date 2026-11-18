package com.myares.olympus.commands;

import com.eu.habbo.Emulator;
import com.eu.habbo.habbohotel.commands.Command;
import com.eu.habbo.habbohotel.commands.CommandHandler;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.OlympusUiPlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The commands this user may run, for the ":" popover of the chat bar, under
 * every name the emulator accepts for them. Same source of truth as the
 * :commands alert (rank permissions), so the list never advertises a command
 * the emulator would refuse.
 */
public class AvailableCommandsComposer extends MessageComposer {
    private static final Logger LOGGER = LoggerFactory.getLogger(AvailableCommandsComposer.class);
    private static final String DESCRIPTION_PREFIX = "commands.description.";

    private final Habbo habbo;

    public AvailableCommandsComposer(Habbo habbo) {
        this.habbo = habbo;
    }

    @Override
    protected ServerMessage composeInternal() {
        List<Command> commands = new ArrayList<>(Emulator.getGameEnvironment().getCommandHandler()
                .getCommandsForRank(this.habbo.getHabboInfo().getRank().getId()));
        commands.addAll(withoutPermission(registered()));

        this.response.init(OlympusUiPlugin.AVAILABLE_COMMANDS);
        write(this.response, commands, command -> command.permission == null
                ? ""
                : Emulator.getTexts().getValue(DESCRIPTION_PREFIX + command.permission, ""));

        return this.response;
    }

    /* The aliases trail the key/description pairs instead of following each key:
       a client built before them stops reading after the pairs and keeps working. */
    static void write(ServerMessage response, List<Command> commands, Function<Command, String> descriptions) {
        response.appendInt(commands.size());

        for (Command command : commands) {
            response.appendString(command.keys.length > 0 ? command.keys[0] : command.permission);
            response.appendString(describe(command, descriptions.apply(command)));
        }

        for (Command command : commands) {
            response.appendInt(Math.max(0, command.keys.length - 1));

            for (int i = 1; i < command.keys.length; i++) {
                response.appendString(command.keys[i]);
            }
        }
    }

    /* getCommandsForRank skips the commands that have no permission (:sit, :about),
       although the emulator runs them for anyone. */
    static List<Command> withoutPermission(Collection<Command> commands) {
        List<Command> open = new ArrayList<>();

        for (Command command : commands) {
            if (command.permission == null) {
                open.add(command);
            }
        }

        return open;
    }

    /* CommandHandler keeps its table private and only lists it by rank. */
    @SuppressWarnings("unchecked")
    static Collection<Command> registered() {
        try {
            Field field = CommandHandler.class.getDeclaredField("commands");
            field.setAccessible(true);

            return new ArrayList<>(((Map<String, Command>) field.get(null)).values());
        } catch (ReflectiveOperationException e) {
            LOGGER.error("Olympus UI -> command table unreachable, the popover leaves out the commands without a permission", e);

            return Collections.emptyList();
        }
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
