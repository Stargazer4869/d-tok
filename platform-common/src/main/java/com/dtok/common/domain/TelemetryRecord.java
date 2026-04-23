package com.dtok.common.domain;

import com.dtok.contracts.model.TelemetryEventType;

import java.time.Instant;
import java.util.UUID;

public record TelemetryRecord(
        String eventId,
        String batchId,
        String userId,
        UUID videoId,
        TelemetryEventType eventType,
        String sessionId,
        Instant clientTs,
        long positionMs,
        long watchMs,
        String feedRequestId,
        int rankPos,
        Instant createdAt
) {
}
