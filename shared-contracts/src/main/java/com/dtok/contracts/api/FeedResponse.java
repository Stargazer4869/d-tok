package com.dtok.contracts.api;

import java.util.List;

public record FeedResponse(
        String feedRequestId,
        List<FeedItem> items,
        String nextCursor
) {
}
