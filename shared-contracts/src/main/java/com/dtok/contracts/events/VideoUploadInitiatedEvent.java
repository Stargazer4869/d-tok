package com.dtok.contracts.events;

import java.time.Instant;
import java.util.UUID;

public record VideoUploadInitiatedEvent(
        UUID uploadSessionId,
        String creatorId,
        String objectKey,
        Instant createdAt
) {
}
