package com.dtok.contracts.api;

import com.dtok.contracts.model.VideoStatus;

import java.util.List;

public record VideoPlaybackInfo(
        String manifestUrl,
        String posterUrl,
        int durationSec,
        VideoStatus status,
        List<String> renditions
) {
}
