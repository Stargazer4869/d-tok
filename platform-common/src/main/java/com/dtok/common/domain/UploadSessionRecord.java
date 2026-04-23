package com.dtok.common.domain;

import com.dtok.contracts.model.UploadSessionStatus;

import java.time.Instant;
import java.util.UUID;

public record UploadSessionRecord(
        UUID uploadSessionId,
        String creatorId,
        String objectKey,
        UploadSessionStatus status,
        UUID videoId,
        Instant createdAt
) {
}
