/*
 * SnowStorm engine ported from Polaris-Emulator (duckietm, GPL-3.0) and adapted to
 * Arcturus Morningstar 3.5.5 for the Olympus UI plugin.
 */
package com.myares.olympus.snowwar;

import com.myares.olympus.snowwar.objects.SnowWarAvatarObject;
import com.eu.habbo.habbohotel.users.Habbo;

/**
 * A participant of one SnowWar match.
 */
public class SnowWarGamePlayer {

    private final Habbo user;
    private final int userId;
    private final int objectId;
    private final int teamId;
    private final SnowWarAttributes attributes = new SnowWarAttributes();

    private volatile SnowWarAvatarObject avatar;
    private volatile boolean stageReady = false;
    private volatile boolean playAgain = false;
    private volatile long lastActionTime = System.currentTimeMillis();
    private volatile boolean idleWarned = false;

    public SnowWarGamePlayer(Habbo user, int objectId, int teamId) {
        this.user = user;
        this.userId = user.getHabboInfo().getId();
        this.objectId = objectId;
        this.teamId = teamId;
    }

    public Habbo getHabbo() {
        return this.user;
    }

    public int getUserId() {
        return this.userId;
    }

    public int getObjectId() {
        return this.objectId;
    }

    public int getTeamId() {
        return this.teamId;
    }

    public SnowWarAvatarObject getAvatar() {
        return this.avatar;
    }

    public void setAvatar(SnowWarAvatarObject avatar) {
        this.avatar = avatar;
    }

    public boolean isStageReady() {
        return this.stageReady;
    }

    public void setStageReady(boolean stageReady) {
        this.stageReady = stageReady;
    }

    public boolean isPlayAgain() {
        return this.playAgain;
    }

    public void setPlayAgain(boolean playAgain) {
        this.playAgain = playAgain;
    }

    public long getLastActionTime() {
        return this.lastActionTime;
    }

    public boolean isIdleWarned() {
        return this.idleWarned;
    }

    public void setIdleWarned(boolean idleWarned) {
        this.idleWarned = idleWarned;
    }

    /** Any input from the player (walk, throw, make a snowball, chat) counts as activity. */
    public void markActive(long now) {
        this.lastActionTime = now;
        this.idleWarned = false;
    }

    public SnowWarAttributes getAttributes() {
        return this.attributes;
    }
}
