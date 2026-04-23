package com.dtok.contracts.events;

import com.dtok.contracts.model.VideoStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record VideoProcessedEvent(
        UUID videoId,
        String creatorId,
        VideoStatus status,
        String manifestPath,
        String posterPath,
        int durationSec,
        List<String> renditions,
        Instant readyAt
) {
}
