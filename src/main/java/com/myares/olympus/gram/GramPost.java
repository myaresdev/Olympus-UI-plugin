package com.myares.olympus.gram;

public final class GramPost {
    public final int postId;
    public final int userId;
    public final String username;
    public final String figure;
    public final int roomId;
    public final String roomName;
    public final int timestamp;
    public final String url;
    public final String message;
    public final int likeCount;
    public final int commentCount;
    public final boolean likedByViewer;

    public GramPost(int postId, int userId, String username, String figure, int roomId, String roomName, int timestamp, String url, String message, int likeCount, int commentCount, boolean likedByViewer) {
        this.postId = postId;
        this.userId = userId;
        this.username = username;
        this.figure = figure;
        this.roomId = roomId;
        this.roomName = roomName;
        this.timestamp = timestamp;
        this.url = url;
        this.message = message;
        this.likeCount = likeCount;
        this.commentCount = commentCount;
        this.likedByViewer = likedByViewer;
    }
}
