/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.incoming;

import com.myares.olympus.snowwar.SnowWarLeaderboardRepository;
import com.myares.olympus.snowwar.SnowWarManager;
import com.eu.habbo.messages.incoming.MessageHandler;
import com.myares.olympus.snowwar.outgoing.SnowStormAllTimeLeaderboardComposer;
import com.myares.olympus.snowwar.outgoing.SnowStormGroupLeaderboardComposer;
import com.myares.olympus.snowwar.outgoing.SnowStormLeaderboardComposer;

/** Shared decoder for the six AIR SnowStorm leaderboard requests. */
abstract class SnowStormLeaderboardEvent extends MessageHandler {

    protected abstract boolean weekly();

    protected abstract boolean friendsOnly();

    protected abstract int responseHeader();

    /** Group tables rank guilds; AIR appends the viewer's favourite guild id. */
    protected boolean groups() {
        return false;
    }

    /** Only the weekly requests carry a week offset, right after the game type. */
    @Override
    public final void handle() throws Exception {
        int gameTypeId = this.packet.readInt();
        int weekOffset = this.weekly() ? this.packet.readInt() : 0;
        int startRank = this.packet.readInt();
        this.packet.readInt(); // scroll direction
        int viewSize = this.packet.readInt();
        int windowSize = this.packet.readInt();

        if (this.client.getHabbo() == null) {
            return;
        }
        if (gameTypeId != 0) {
            return;
        }

        int userId = this.client.getHabbo().getHabboInfo().getId();
        SnowWarManager manager = SnowWarManager.getInstance();
        if (!manager.allowPacket(userId)) {
            return;
        }

        int limit = Math.max(viewSize, windowSize);
        if (this.groups()) {
            SnowWarLeaderboardRepository.GroupPage groupPage =
                    manager.getGroupLeaderboard(userId, this.weekly(), weekOffset, startRank, limit);
            this.client.sendResponse(
                    new SnowStormGroupLeaderboardComposer(this.responseHeader(), this.weekly(), groupPage));
            return;
        }

        SnowWarLeaderboardRepository.Page page =
                manager.getLeaderboard(userId, this.weekly(), this.friendsOnly(), weekOffset, startRank, limit);
        // AIR's all-time tables use Game2LeaderboardParser, which has no week
        // header; only the weekly views carry the year/week/offset prefix.
        this.client.sendResponse(
                this.weekly()
                        ? new SnowStormLeaderboardComposer(this.responseHeader(), page)
                        : new SnowStormAllTimeLeaderboardComposer(this.responseHeader(), page));
    }
}
