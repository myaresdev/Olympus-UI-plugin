package com.myares.olympus.gram;

import java.util.List;

public final class GramFeedPage {
    public final int page;
    public final int userId;
    public final boolean hasMore;
    public final List<GramPost> posts;

    public GramFeedPage(int page, int userId, boolean hasMore, List<GramPost> posts) {
        this.page = page;
        this.userId = userId;
        this.hasMore = hasMore;
        this.posts = posts;
    }
}
