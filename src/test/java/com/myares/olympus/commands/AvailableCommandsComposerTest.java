package com.myares.olympus.commands;

import com.eu.habbo.habbohotel.commands.Command;
import com.eu.habbo.habbohotel.commands.CommandHandler;
import com.eu.habbo.habbohotel.gameclients.GameClient;
import com.eu.habbo.messages.ServerMessage;
import com.myares.olympus.OlympusUiPlugin;
import io.netty.buffer.ByteBuf;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AvailableCommandsComposerTest {
    private static Command command(String... keys) {
        return commandWith("cmd_test", keys);
    }

    private static Command commandWith(String permission, String... keys) {
        return new Command(permission, keys) {
            @Override
            public boolean handle(GameClient gameClient, String[] params) {
                return true;
            }
        };
    }

    private static String readString(ByteBuf buf) {
        byte[] data = new byte[buf.readShort()];
        buf.readBytes(data);
        return new String(data, StandardCharsets.UTF_8);
    }

    @Test
    public void writesEveryAliasAfterTheKeyDescriptionPairs() {
        Command catalogue = commandWith("cmd_update_catalogue", "reload_catalogue", "update_catalog", "update_shop");
        Command sit = commandWith(null, "sit");
        ServerMessage message = new ServerMessage(OlympusUiPlugin.AVAILABLE_COMMANDS);

        AvailableCommandsComposer.write(message, Arrays.asList(catalogue, sit),
                command -> command == catalogue ? ":update_catalog" : "Sit down.");

        ByteBuf buf = message.get();
        try {
            assertEquals(buf.readableBytes() - 4, buf.readInt());
            assertEquals(OlympusUiPlugin.AVAILABLE_COMMANDS, buf.readShort());

            assertEquals(2, buf.readInt());
            assertEquals("reload_catalogue", readString(buf));
            assertEquals("", readString(buf));
            assertEquals("sit", readString(buf));
            assertEquals("Sit down.", readString(buf));

            assertEquals(2, buf.readInt());
            assertEquals("update_catalog", readString(buf));
            assertEquals("update_shop", readString(buf));
            assertEquals(0, buf.readInt());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    public void keepsOnlyTheCommandsAnyoneMayRun() {
        Command sit = commandWith(null, "sit");

        assertEquals(Collections.singletonList(sit),
                AvailableCommandsComposer.withoutPermission(Arrays.asList(command("empty"), sit, command("ban"))));
    }

    @Test
    public void reachesTheCommandTableOfTheEmulator() {
        Command sit = commandWith(null, "sit");
        CommandHandler.addCommand(sit);

        assertTrue(AvailableCommandsComposer.registered().contains(sit));
    }

    @Test
    public void keepsOnlyTheArgumentHintOfAUsageString() {
        assertEquals("<username>", AvailableCommandsComposer.describe(command("empty"), ":empty <username>"));
    }

    @Test
    public void dropsAUsageStringThatOnlyRepeatsTheKey() {
        assertEquals("", AvailableCommandsComposer.describe(command("commands"), ":commands"));
    }

    @Test
    public void recognisesUsageWrittenWithAnotherAlias() {
        assertEquals("<speed>", AvailableCommandsComposer.describe(command("speed", "setspeed"), ":setspeed <speed>"));
    }

    @Test
    public void leavesProseDescriptionsAlone() {
        assertEquals("Enables / Disables the tradelock for a user.",
                AvailableCommandsComposer.describe(command("tradelock"), "Enables / Disables the tradelock for a user."));
    }
}
