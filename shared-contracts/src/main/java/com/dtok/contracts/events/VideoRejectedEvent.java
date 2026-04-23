package com.dtok.contracts.events;

import java.time.Instant;
import java.util.UUID;

public record VideoRejectedEvent(
        UUID videoId,
        String creatorId,
        String reason,
        Instant rejectedAt
) {
}
