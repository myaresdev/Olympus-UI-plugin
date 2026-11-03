package com.myares.olympus.gram;

public final class GramPost {
    public final int photoId;
    public final int userId;
    public final String username;
    public final String figure;
    public final int roomId;
    public final String roomName;
    public final int timestamp;
    public final String url;
    public final int likeCount;
    public final int commentCount;
    public final boolean likedByViewer;

    public GramPost(int photoId, int userId, String username, String figure, int roomId, String roomName, int timestamp, String url, int likeCount, int commentCount, boolean likedByViewer) {
        this.photoId = photoId;
        this.userId = userId;
        this.username = username;
        this.figure = figure;
        this.roomId = roomId;
        this.roomName = roomName;
        this.timestamp = timestamp;
        this.url = url;
        this.likeCount = likeCount;
        this.commentCount = commentCount;
        this.likedByViewer = likedByViewer;
    }
}
