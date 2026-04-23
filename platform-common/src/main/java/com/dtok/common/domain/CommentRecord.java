package com.dtok.common.domain;

import java.time.Instant;
import java.util.UUID;

public record CommentRecord(
        UUID commentId,
        UUID videoId,
        String userId,
        String text,
        Instant createdAt
) {
}
