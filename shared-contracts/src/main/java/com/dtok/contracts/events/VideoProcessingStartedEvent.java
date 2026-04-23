package com.dtok.contracts.events;

import java.time.Instant;
import java.util.UUID;

public record VideoProcessingStartedEvent(
        UUID videoId,
        String creatorId,
        Instant startedAt
) {
}
