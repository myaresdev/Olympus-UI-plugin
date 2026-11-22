/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar.outgoing;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import com.myares.olympus.snowwar.SnowWarArenaDefinition;
import com.eu.habbo.habbohotel.users.Habbo;
import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;
import com.myares.olympus.snowwar.SnowWarHeaders;

/**
 * Provisional lobby line-up broadcast during the pre-match countdown so the
 * client can show a "getting ready" screen with the waiting players already
 * split into their teams (Red / Blue), before the arena splash.
 *
 * <p>The real match (and its object ids) only exists once the countdown hits
 * zero, so this carries no object ids - the team split is computed the same
 * round-robin way {@code SnowWarGame} does at creation ({@code index %
 * teamCount}). Player records are written in the SnowWarPlayerData wire shape
 * (objectId, userId, teamId, name, look, gender) with objectId 0 so the client
 * can reuse the existing player parser. The AIR GameLobbyPlayerData skill
 * level (1..30) follows as an optional tail {@code int count, [userId,
 * skillLevel]} after the arena list.
 */
public class SnowStormLobbyTeamsComposer extends MessageComposer {

    private final List<Habbo> players;
    private final int teamCount;
    private final int leaderUserId;
    private final int selectedArenaId;
    private final List<SnowWarArenaDefinition> arenas;
    private final Map<Integer, Integer> skillLevels;
    private final Map<Integer, Integer> teams;

    public SnowStormLobbyTeamsComposer(
            List<Habbo> players,
            int teamCount,
            int leaderUserId,
            int selectedArenaId,
            List<SnowWarArenaDefinition> arenas) {
        this(players, teamCount, leaderUserId, selectedArenaId, arenas, Collections.emptyMap());
    }

    public SnowStormLobbyTeamsComposer(
            List<Habbo> players,
            int teamCount,
            int leaderUserId,
            int selectedArenaId,
            List<SnowWarArenaDefinition> arenas,
            Map<Integer, Integer> skillLevels) {
        this(players, teamCount, leaderUserId, selectedArenaId, arenas, skillLevels, Collections.emptyMap());
    }

    /** {@code teams}: userId to team, as the match will split them (SnowWarTeams); empty = round robin. */
    public SnowStormLobbyTeamsComposer(
            List<Habbo> players,
            int teamCount,
            int leaderUserId,
            int selectedArenaId,
            List<SnowWarArenaDefinition> arenas,
            Map<Integer, Integer> skillLevels,
            Map<Integer, Integer> teams) {
        this.teams = teams;
        this.players = players;
        this.teamCount = teamCount;
        this.leaderUserId = leaderUserId;
        this.selectedArenaId = selectedArenaId;
        this.arenas = arenas;
        this.skillLevels = skillLevels;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(SnowWarHeaders.SnowStormLobbyTeamsComposer);

        this.response.appendInt(this.teamCount);
        this.response.appendInt(this.players.size());

        int index = 0;
        for (Habbo user : this.players) {
            this.response.appendInt(0); // objectId - not assigned until match creation
            this.response.appendInt(user.getHabboInfo().getId());
            this.response.appendInt(this.teams.getOrDefault(user.getHabboInfo().getId(), index % this.teamCount));
            this.response.appendString(user.getHabboInfo().getUsername());
            this.response.appendString(user.getHabboInfo().getLook());
            this.response.appendString(user.getHabboInfo().getGender().name().toUpperCase());
            index++;
        }

        this.response.appendInt(this.leaderUserId);
        this.response.appendInt(this.selectedArenaId);
        this.response.appendInt(this.arenas.size());
        for (SnowWarArenaDefinition arena : this.arenas) {
            this.response.appendInt(arena.id());
            this.response.appendString(arena.name());
            this.response.appendBoolean(arena.official());
        }

        this.response.appendInt(this.players.size());
        for (Habbo user : this.players) {
            this.response.appendInt(user.getHabboInfo().getId());
            this.response.appendInt(
                    this.skillLevels.getOrDefault(user.getHabboInfo().getId(), 1));
        }

        return this.response;
    }
}
