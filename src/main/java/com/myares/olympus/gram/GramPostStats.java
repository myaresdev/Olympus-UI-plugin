package com.myares.olympus.gram;

public final class GramPostStats {
    public final int postId;
    public final int likeCount;
    public final int commentCount;
    public final boolean likedByViewer;

    public GramPostStats(int postId, int likeCount, int commentCount, boolean likedByViewer) {
        this.postId = postId;
        this.likeCount = likeCount;
        this.commentCount = commentCount;
        this.likedByViewer = likedByViewer;
    }
}
