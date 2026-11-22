package com.myares.olympus.snowwar;

import com.eu.habbo.messages.incoming.MessageHandler;
import com.myares.olympus.snowwar.gamecenter.GameCenterCheckDirectoryStatusEvent;
import com.myares.olympus.snowwar.gamecenter.GameCenterJoinGameEvent;
import com.myares.olympus.snowwar.gamecenter.GameCenterRequestAccountStatusEvent;
import com.myares.olympus.snowwar.gamecenter.GameCenterRequestGamesEvent;
import com.myares.olympus.snowwar.gamecenter.GetSnowWarGameTokensOfferEvent;
import com.myares.olympus.snowwar.gamecenter.PurchaseSnowWarGameTokensOfferEvent;
import com.myares.olympus.snowwar.incoming.SnowStormCreateSnowballEvent;
import com.myares.olympus.snowwar.incoming.SnowStormEditRoomEvent;
import com.myares.olympus.snowwar.incoming.SnowStormExitEditorEvent;
import com.myares.olympus.snowwar.incoming.SnowStormExitGameEvent;
import com.myares.olympus.snowwar.incoming.SnowStormGameChatEvent;
import com.myares.olympus.snowwar.incoming.SnowStormGetAllTimeFriendsLeaderboardEvent;
import com.myares.olympus.snowwar.incoming.SnowStormGetAllTimeLeaderboardEvent;
import com.myares.olympus.snowwar.incoming.SnowStormGetTotalGroupLeaderboardEvent;
import com.myares.olympus.snowwar.incoming.SnowStormGetWeeklyFriendsLeaderboardEvent;
import com.myares.olympus.snowwar.incoming.SnowStormGetWeeklyGroupLeaderboardEvent;
import com.myares.olympus.snowwar.incoming.SnowStormGetWeeklyLeaderboardEvent;
import com.myares.olympus.snowwar.incoming.SnowStormJoinQueueEvent;
import com.myares.olympus.snowwar.incoming.SnowStormLeaveQueueEvent;
import com.myares.olympus.snowwar.incoming.SnowStormLoadStageReadyEvent;
import com.myares.olympus.snowwar.incoming.SnowStormPlayAgainEvent;
import com.myares.olympus.snowwar.incoming.SnowStormRequestFullGameStatusEvent;
import com.myares.olympus.snowwar.incoming.SnowStormSaveEditorEvent;
import com.myares.olympus.snowwar.incoming.SnowStormSelectArenaEvent;
import com.myares.olympus.snowwar.incoming.SnowStormThrowAtLocationEvent;
import com.myares.olympus.snowwar.incoming.SnowStormThrowAtPlayerEvent;
import com.myares.olympus.snowwar.incoming.SnowStormWalkEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The client packets SnowStorm answers. Arcturus 3.5.5 registers none of the game's own
 * packets; the three stock game center handlers listed first are replaced because the
 * stock ones know nothing about SnowStorm (queue, games left, directory status).
 */
public final class SnowWarPackets {
    private SnowWarPackets() {
    }

    public static Map<Integer, Class<? extends MessageHandler>> handlers() {
        Map<Integer, Class<? extends MessageHandler>> handlers = new LinkedHashMap<>();

        handlers.put(SnowWarHeaders.GAME_CENTER_REQUEST_GAMES, GameCenterRequestGamesEvent.class);
        handlers.put(SnowWarHeaders.GAME_CENTER_JOIN_GAME, GameCenterJoinGameEvent.class);
        handlers.put(SnowWarHeaders.GAME_CENTER_REQUEST_ACCOUNT_STATUS, GameCenterRequestAccountStatusEvent.class);
        handlers.put(SnowWarHeaders.GAME_CENTER_CHECK_DIRECTORY_STATUS, GameCenterCheckDirectoryStatusEvent.class);
        handlers.put(SnowWarHeaders.GET_GAME_TOKENS_OFFER, GetSnowWarGameTokensOfferEvent.class);
        handlers.put(SnowWarHeaders.PURCHASE_GAME_TOKENS_OFFER, PurchaseSnowWarGameTokensOfferEvent.class);

        handlers.put(SnowWarHeaders.LOAD_STAGE_READY, SnowStormLoadStageReadyEvent.class);
        handlers.put(SnowWarHeaders.EXIT_GAME, SnowStormExitGameEvent.class);
        handlers.put(SnowWarHeaders.WALK, SnowStormWalkEvent.class);
        handlers.put(SnowWarHeaders.THROW_AT_LOCATION, SnowStormThrowAtLocationEvent.class);
        handlers.put(SnowWarHeaders.THROW_AT_PLAYER, SnowStormThrowAtPlayerEvent.class);
        handlers.put(SnowWarHeaders.CREATE_SNOWBALL, SnowStormCreateSnowballEvent.class);
        handlers.put(SnowWarHeaders.REQUEST_FULL_GAME_STATUS, SnowStormRequestFullGameStatusEvent.class);
        handlers.put(SnowWarHeaders.PLAY_AGAIN, SnowStormPlayAgainEvent.class);
        handlers.put(SnowWarHeaders.GAME_CHAT, SnowStormGameChatEvent.class);
        handlers.put(SnowWarHeaders.EDIT_ROOM, SnowStormEditRoomEvent.class);
        handlers.put(SnowWarHeaders.SAVE_EDITOR, SnowStormSaveEditorEvent.class);
        handlers.put(SnowWarHeaders.JOIN_QUEUE, SnowStormJoinQueueEvent.class);
        handlers.put(SnowWarHeaders.LEAVE_QUEUE, SnowStormLeaveQueueEvent.class);
        handlers.put(SnowWarHeaders.EXIT_EDITOR, SnowStormExitEditorEvent.class);
        handlers.put(SnowWarHeaders.SELECT_ARENA, SnowStormSelectArenaEvent.class);

        handlers.put(SnowWarHeaders.GET_ALL_TIME_LEADERBOARD, SnowStormGetAllTimeLeaderboardEvent.class);
        handlers.put(SnowWarHeaders.GET_ALL_TIME_FRIENDS_LEADERBOARD, SnowStormGetAllTimeFriendsLeaderboardEvent.class);
        handlers.put(SnowWarHeaders.GET_WEEKLY_LEADERBOARD, SnowStormGetWeeklyLeaderboardEvent.class);
        handlers.put(SnowWarHeaders.GET_WEEKLY_FRIENDS_LEADERBOARD, SnowStormGetWeeklyFriendsLeaderboardEvent.class);
        handlers.put(SnowWarHeaders.GET_TOTAL_GROUP_LEADERBOARD, SnowStormGetTotalGroupLeaderboardEvent.class);
        handlers.put(SnowWarHeaders.GET_WEEKLY_GROUP_LEADERBOARD, SnowStormGetWeeklyGroupLeaderboardEvent.class);

        return handlers;
    }
}
