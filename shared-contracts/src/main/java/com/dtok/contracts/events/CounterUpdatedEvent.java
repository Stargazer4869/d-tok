package com.dtok.contracts.events;

import java.time.Instant;
import java.util.UUID;

public record CounterUpdatedEvent(
        UUID videoId,
        long likeCount,
        long commentCount,
        long viewCount,
        Instant updatedAt
) {
}
