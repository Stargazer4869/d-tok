package com.dtok.contracts.events;

import com.dtok.contracts.model.TelemetryEventType;

import java.time.Instant;
import java.util.UUID;

public record TelemetryRecordedEvent(
        String eventId,
        String batchId,
        String userId,
        UUID videoId,
        TelemetryEventType type,
        String sessionId,
        Instant clientTs,
        long positionMs,
        long watchMs,
        String feedRequestId,
        int rankPos,
        Instant recordedAt
) {
}
