package com.dtok.contracts.api;

import com.dtok.contracts.model.VideoStatus;

import java.time.Instant;
import java.util.UUID;

public record VideoResponse(
        UUID videoId,
        String creatorId,
        String title,
        String description,
        VideoStatus status,
        VideoPlaybackInfo playbackInfo,
        long likeCount,
        long commentCount,
        long viewCount,
        Instant createdAt
) {
}
