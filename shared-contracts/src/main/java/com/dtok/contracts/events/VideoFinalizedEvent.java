package com.dtok.contracts.events;

import java.time.Instant;
import java.util.UUID;

public record VideoFinalizedEvent(
        UUID videoId,
        UUID uploadSessionId,
        String creatorId,
        String objectKey,
        String title,
        String description,
        int durationSec,
        Instant finalizedAt
) {
}
