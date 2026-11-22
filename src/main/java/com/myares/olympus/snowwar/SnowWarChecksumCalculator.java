/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar;

import java.util.List;
import com.myares.olympus.snowwar.objects.SnowWarMachineObject;
import com.myares.olympus.snowwar.objects.SnowWarPileObject;
import com.myares.olympus.snowwar.objects.SnowWarSnowballObject;
import com.myares.olympus.snowwar.objects.SnowWarTreeObject;

/**
 * Deterministic game state checksum (README 13 / 12.2).
 * MUST be calculated BEFORE deferred state changes are applied.
 * Plain 32-bit int arithmetic; overflow wraps identically on the client.
 */
public final class SnowWarChecksumCalculator {

    private SnowWarChecksumCalculator() {}

    public static int calculate(SnowWarGame game, List<SnowWarSnowballObject> snowballs, int turn) {
        int checksum = SnowWarMath.iterateSeed(turn);

        for (SnowWarMachineObject machine : game.getMachines()) {
            checksum += machine.getChecksumContribution();
        }

        for (SnowWarPileObject pile : game.getPiles()) {
            if (pile.isAlive()) {
                checksum += pile.getChecksumContribution();
            }
        }

        for (SnowWarTreeObject tree : game.getTrees()) {
            if (tree.isAlive()) {
                checksum += tree.getChecksumContribution();
            }
        }

        for (SnowWarGamePlayer player : game.getActivePlayers()) {
            if (player.getAvatar() != null) {
                checksum += player.getAvatar().getChecksumContribution();
            }
        }

        for (SnowWarSnowballObject ball : snowballs) {
            checksum += ball.getChecksumContribution();
        }

        return checksum;
    }
}
