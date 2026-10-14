package com.myares.olympus.badges;

import com.eu.habbo.messages.ServerMessage;
import com.eu.habbo.messages.outgoing.MessageComposer;

public class BadgeLeaderboardComposer extends MessageComposer {
    private final BadgeLeaderboard.Snapshot snapshot;
    private final int viewerUserId;

    public BadgeLeaderboardComposer(BadgeLeaderboard.Snapshot snapshot, int viewerUserId) {
        this.snapshot = snapshot;
        this.viewerUserId = viewerUserId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(BadgeLeaderboard.BADGE_LEADERBOARD);
        this.response.appendInt(this.viewerUserId);

        this.response.appendInt(this.snapshot.badgeStats.size());
        for (BadgeLeaderboard.Stat stat : this.snapshot.badgeStats) {
            this.response.appendString(stat.badgeCode);
            this.response.appendInt(stat.ownerCount);
            this.response.appendString(stat.rarity);
        }

        for (int threshold : this.snapshot.thresholds) this.response.appendInt(threshold);

        this.appendBoard(this.snapshot.totalBadges);
        this.appendBoard(this.snapshot.achievementLevel);
        for (BadgeLeaderboard.Board board : this.snapshot.rarity) this.appendBoard(board);

        return this.response;
    }

    private void appendBoard(BadgeLeaderboard.Board board) {
        this.response.appendInt(board.totalPlayers);
        this.response.appendInt(board.entries.size());
        for (BadgeLeaderboard.Entry entry : board.entries) this.appendEntry(entry);

        BadgeLeaderboard.Entry viewer = board.viewerEntry(this.viewerUserId);
        this.response.appendBoolean(viewer != null);
        if (viewer != null) this.appendEntry(viewer);
    }

    private void appendEntry(BadgeLeaderboard.Entry entry) {
        this.response.appendInt(entry.userId);
        this.response.appendString(entry.username);
        this.response.appendString(entry.figure);
        this.response.appendInt(entry.score);
        this.response.appendInt(entry.rank);
    }
}
