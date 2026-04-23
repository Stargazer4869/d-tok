package com.dtok.contracts.events;

import com.dtok.contracts.model.InteractionType;

import java.time.Instant;
import java.util.UUID;

public record UserInteractionEvent(
        String interactionId,
        InteractionType type,
        String userId,
        String creatorId,
        UUID videoId,
        UUID commentId,
        Instant occurredAt
) {
}
