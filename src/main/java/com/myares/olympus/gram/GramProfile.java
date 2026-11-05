package com.myares.olympus.gram;

public final class GramProfile {
    public final int userId;
    public final String username;
    public final String figure;
    public final String motto;
    public final int postCount;
    public final int followerCount;
    public final int followingCount;
    public final boolean followedByViewer;

    public GramProfile(int userId, String username, String figure, String motto, int postCount, int followerCount, int followingCount, boolean followedByViewer) {
        this.userId = userId;
        this.username = username;
        this.figure = figure;
        this.motto = motto;
        this.postCount = postCount;
        this.followerCount = followerCount;
        this.followingCount = followingCount;
        this.followedByViewer = followedByViewer;
    }
}
