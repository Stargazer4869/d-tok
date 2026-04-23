package com.dtok.contracts.api;

import com.dtok.contracts.model.TelemetryEventType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record TelemetryEventInput(
        @NotBlank
        String eventId,
        @NotNull
        UUID videoId,
        @NotNull
        TelemetryEventType type,
        @NotBlank
        String sessionId,
        @NotNull
        Instant clientTs,
        @Min(0)
        long positionMs,
        @Min(0)
        long watchMs,
        String feedRequestId,
        int rankPos
) {
}
