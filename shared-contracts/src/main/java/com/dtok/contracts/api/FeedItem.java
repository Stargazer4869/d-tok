package com.dtok.contracts.api;

import java.util.UUID;

public record FeedItem(
        UUID videoId,
        String creatorId,
        String title,
        String description,
        VideoPlaybackInfo playbackInfo,
        long likeCount,
        long commentCount,
        long viewCount
) {
}
