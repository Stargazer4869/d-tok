package com.dtok.common.domain;

import com.dtok.contracts.model.VideoStatus;

import java.time.Instant;
import java.util.UUID;

public record VideoRecord(
        UUID videoId,
        String creatorId,
        UUID uploadSessionId,
        String title,
        String description,
        VideoStatus status,
        String objectKey,
        String manifestPath,
        String posterPath,
        int durationSec,
        Instant createdAt,
        Instant updatedAt,
        Instant readyAt,
        long likeCount,
        long commentCount,
        long viewCount
) {
    public VideoRecord withStatus(VideoStatus nextStatus, Instant updatedAt) {
        return new VideoRecord(
                videoId,
                creatorId,
                uploadSessionId,
                title,
                description,
                nextStatus,
                objectKey,
                manifestPath,
                posterPath,
                durationSec,
                createdAt,
                updatedAt,
                readyAt,
                likeCount,
                commentCount,
                viewCount
        );
    }
}
