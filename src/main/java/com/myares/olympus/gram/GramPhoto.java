package com.myares.olympus.gram;

/** A camera photo the player owns as furni, read from the item's extra data. */
public final class GramPhoto {
    public final int itemId;
    public final String url;
    public final int timestamp;
    public final int roomId;

    public GramPhoto(int itemId, String url, int timestamp, int roomId) {
        this.itemId = itemId;
        this.url = url;
        this.timestamp = timestamp;
        this.roomId = roomId;
    }
}
