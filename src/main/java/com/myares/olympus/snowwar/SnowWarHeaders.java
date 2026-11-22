package com.myares.olympus.snowwar;

/**
 * Packet headers of the SnowStorm protocol. Arcturus 3.5.5 ships no SnowStorm composer and
 * numbers two leaderboard headers differently from the client, so the values the client
 * reads are kept here instead of being taken from the emulator's Outgoing table.
 */
public final class SnowWarHeaders {
    private SnowWarHeaders() {
    }

    public static final int Game2FriendsLeaderboardComposer = 47;
    public static final int Game2GameNotFoundComposer = 444;
    public static final int Game2InArenaQueueComposer = 872;
    public static final int Game2TotalGroupLeaderboardComposer = 1769;
    public static final int UnknownComposer_1741 = 2246;
    public static final int Game2TotalLeaderboardComposer = 2594;
    public static final int GameCenterAccountInfoComposer = 2893;
    public static final int Game2WeeklyGroupLeaderboardComposer = 2956;
    public static final int SnowWarGameTokensComposer = 3419;
    public static final int Game2GameCancelledComposer = 3493;
    public static final int Game2UserBlockedComposer = 3508;
    public static final int UnknowComposer_1390 = 3512;
    public static final int WeeklyCompetitiveFriendsLeaderboardComposer = 3560;

    public static final int SnowStormQuePositionComposer = 5001;
    public static final int SnowStormStartLobbyCounterComposer = 5003;
    public static final int SnowStormGameEndedComposer = 5006;
    public static final int SnowStormLobbyTeamsComposer = 5007;
    public static final int SnowStormGamesLeftComposer = 5010;
    public static final int SnowStormGamesInformationComposer = 5012;
    public static final int SnowStormGameStatusComposer = 5015;
    public static final int SnowStormFullGameStatusComposer = 5016;
    public static final int SnowStormOnStageStartComposer = 5017;
    public static final int SnowStormIntializeGameArenaViewComposer = 5018;
    public static final int SnowStormRejoinPreviousRoomComposer = 5019;
    public static final int SnowStormLevelDataComposer = 5021;
    public static final int SnowStormOnGameEndingComposer = 5022;
    public static final int SnowStormUserChatMessageComposer = 5023;
    public static final int SnowStormOnStageRunningComposer = 5024;
    public static final int SnowStormOnStageEndingComposer = 5025;
    public static final int SnowStormOnPlayerExitedArenaComposer = 5027;
    public static final int SnowStormGenericErrorComposer = 5028;
    public static final int SnowStormUserRematchedComposer = 5029;

    /* Client -> server. */
    public static final int GAME_CENTER_REQUEST_GAMES = 741;
    public static final int GAME_CENTER_JOIN_GAME = 1458;
    public static final int GAME_CENTER_REQUEST_ACCOUNT_STATUS = 3171;
    public static final int GAME_CENTER_CHECK_DIRECTORY_STATUS = 3259;
    public static final int PURCHASE_GAME_TOKENS_OFFER = 391;
    public static final int GET_GAME_TOKENS_OFFER = 980;
    public static final int GET_TOTAL_GROUP_LEADERBOARD = 1776;
    public static final int GET_WEEKLY_GROUP_LEADERBOARD = 2691;

    public static final int LOAD_STAGE_READY = 6000;
    public static final int EXIT_GAME = 6001;
    public static final int WALK = 6003;
    public static final int THROW_AT_LOCATION = 6004;
    public static final int THROW_AT_PLAYER = 6005;
    public static final int CREATE_SNOWBALL = 6006;
    public static final int REQUEST_FULL_GAME_STATUS = 6007;
    public static final int PLAY_AGAIN = 6008;
    public static final int GAME_CHAT = 6009;
    public static final int EDIT_ROOM = 6010;
    public static final int SAVE_EDITOR = 6011;
    public static final int JOIN_QUEUE = 6012;
    public static final int LEAVE_QUEUE = 6013;
    public static final int EXIT_EDITOR = 6014;
    public static final int SELECT_ARENA = 6015;
    public static final int GET_ALL_TIME_LEADERBOARD = 6027;
    public static final int GET_ALL_TIME_FRIENDS_LEADERBOARD = 6028;
    public static final int GET_WEEKLY_LEADERBOARD = 6029;
    public static final int GET_WEEKLY_FRIENDS_LEADERBOARD = 6030;
}
