package com.dtok.contracts.events;

import java.time.Instant;
import java.util.UUID;

public record FeedFeaturesUpdatedEvent(
        String userId,
        UUID videoId,
        Instant updatedAt
) {
}
