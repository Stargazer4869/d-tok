package com.dtok.api.service;

import com.dtok.common.domain.VideoRecord;
import com.dtok.common.media.MediaStorageService;
import com.dtok.contracts.api.VideoPlaybackInfo;
import com.dtok.contracts.api.VideoResponse;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class VideoMapper {

    private final MediaStorageService mediaStorageService;

    public VideoMapper(MediaStorageService mediaStorageService) {
        this.mediaStorageService = mediaStorageService;
    }

    public VideoResponse toResponse(VideoRecord record) {
        VideoPlaybackInfo playbackInfo = null;
        if (record.manifestPath() != null && record.posterPath() != null) {
            playbackInfo = new VideoPlaybackInfo(
                    mediaStorageService.resolvePublicUrl(record.manifestPath()),
                    mediaStorageService.resolvePublicUrl(record.posterPath()),
                    record.durationSec(),
                    record.status(),
                    List.of("hls-360p")
            );
        }
        return new VideoResponse(
                record.videoId(),
                record.creatorId(),
                record.title(),
                record.description(),
                record.status(),
                playbackInfo,
                record.likeCount(),
                record.commentCount(),
                record.viewCount(),
                record.createdAt()
        );
    }
}
