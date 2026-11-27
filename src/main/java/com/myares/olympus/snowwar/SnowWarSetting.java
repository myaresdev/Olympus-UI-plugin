package com.myares.olympus.snowwar;

import com.eu.habbo.Emulator;

/**
 * The emulator_settings rows SnowStorm reads. The value next to a key is both what the migration
 * seeds and what a read falls back to while the row is missing, so the two cannot drift apart.
 */
public enum SnowWarSetting {
    ENABLED("gamecenter.snowwar.enabled", "1"),
    MINIMUM_PLAYERS("gamecenter.snowwar.players.min", "2"),
    LOBBY_COUNTDOWN_SECONDS("gamecenter.snowwar.game.start.time", "15"),
    GAME_LENGTH_SECONDS("gamecenter.snowwar.game.length.seconds", "180"),
    PREPARING_SECONDS("gamecenter.snowwar.preparing.seconds", "10"),
    RESTART_SECONDS("gamecenter.snowwar.restart.seconds", "30"),
    MAXIMUM_MATCH_PLAYERS("gamecenter.snowwar.queue.match.max", "8"),
    MAXIMUM_CONCURRENT_GAMES("gamecenter.snowwar.games.max.concurrent", "1"),
    BASE_MAP_MODEL("gamecenter.snowwar.map.model.1", SnowWarMigration.BASE_MODEL),
    IDLE_TIMEOUT_SECONDS("gamecenter.snowwar.idle.timeout.seconds", "60"),
    IDLE_WARNING_SECONDS("gamecenter.snowwar.idle.warning.seconds", "15"),
    ARCTIC_BACKGROUND("gamecenter.snowwar.arctic.bg", "https://images.habbo.com/c_images/DEV_tests/snst_bg_1_a_big.png"),
    DRAGONCAVE_BACKGROUND("gamecenter.snowwar.dragoncave.bg", "https://images.habbo.com/c_images/DEV_tests/snst_bg_2_big.png"),
    FIGHTNIGHT_BACKGROUND("gamecenter.snowwar.fightnight.bg", "https://images.habbo.com/c_images/DEV_tests/snst_bg_3_noscale.png"),
    LEAVE_BLOCK_SECONDS("gamecenter.game.leave.block.seconds", "180"),
    FREE_GAMES_PER_DAY("gamecenter.games.free.daily", "10"),
    FRIEND_ACTIVITY("hotel.friendbar.activity.games", "1");

    public final String key;
    public final String seed;

    SnowWarSetting(String key, String seed) {
        this.key = key;
        this.seed = seed;
    }

    public int asInt() {
        return Emulator.getConfig().getInt(this.key, Integer.parseInt(this.seed));
    }

    public boolean isOn() {
        return Emulator.getConfig().getBoolean(this.key, "1".equals(this.seed));
    }
}
