package com.myares.olympus.gram;

public final class GramComment {
    public final int id;
    public final int userId;
    public final String username;
    public final String figure;
    public final String message;
    public final int timestamp;
    public final boolean canDelete;

    public GramComment(int id, int userId, String username, String figure, String message, int timestamp, boolean canDelete) {
        this.id = id;
        this.userId = userId;
        this.username = username;
        this.figure = figure;
        this.message = message;
        this.timestamp = timestamp;
        this.canDelete = canDelete;
    }
}
