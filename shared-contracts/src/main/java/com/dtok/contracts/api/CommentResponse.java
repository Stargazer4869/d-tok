package com.dtok.contracts.api;

import java.time.Instant;
import java.util.UUID;

public record CommentResponse(
        UUID commentId,
        String userId,
        String text,
        Instant createdAt
) {
}
