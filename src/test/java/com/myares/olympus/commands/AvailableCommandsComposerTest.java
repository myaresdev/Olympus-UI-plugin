package com.myares.olympus.commands;

import com.eu.habbo.habbohotel.commands.Command;
import com.eu.habbo.habbohotel.gameclients.GameClient;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AvailableCommandsComposerTest {
    private static Command command(String... keys) {
        return new Command("cmd_test", keys) {
            @Override
            public boolean handle(GameClient gameClient, String[] params) {
                return true;
            }
        };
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
