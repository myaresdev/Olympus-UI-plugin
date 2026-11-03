package com.myares.olympus.gram;

public final class GramPostStats {
    public final int photoId;
    public final int likeCount;
    public final int commentCount;
    public final boolean likedByViewer;

    public GramPostStats(int photoId, int likeCount, int commentCount, boolean likedByViewer) {
        this.photoId = photoId;
        this.likeCount = likeCount;
        this.commentCount = commentCount;
        this.likedByViewer = likedByViewer;
    }
}
