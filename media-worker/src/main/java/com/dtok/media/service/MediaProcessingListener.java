package com.dtok.media.service;

import com.dtok.common.domain.VideoRecord;
import com.dtok.common.media.MediaStorageService;
import com.dtok.common.messaging.EventPublisher;
import com.dtok.common.persistence.VideoRepository;
import com.dtok.contracts.Topics;
import com.dtok.contracts.events.VideoFinalizedEvent;
import com.dtok.contracts.events.VideoProcessedEvent;
import com.dtok.contracts.events.VideoProcessingStartedEvent;
import com.dtok.contracts.events.VideoRejectedEvent;
import com.dtok.contracts.model.VideoStatus;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class MediaProcessingListener {

    private final VideoRepository videoRepository;
    private final MediaStorageService mediaStorageService;
    private final EventPublisher eventPublisher;

    public MediaProcessingListener(
            VideoRepository videoRepository,
            MediaStorageService mediaStorageService,
            EventPublisher eventPublisher
    ) {
        this.videoRepository = videoRepository;
        this.mediaStorageService = mediaStorageService;
        this.eventPublisher = eventPublisher;
    }

    @KafkaListener(topics = Topics.VIDEO_FINALIZED, groupId = "media-worker")
    public void onVideoFinalized(VideoFinalizedEvent event) throws Exception {
        VideoRecord current = videoRepository.findById(event.videoId()).orElse(null);
        if (current == null) {
            return;
        }

        Instant now = Instant.now();
        videoRepository.updateStatus(event.videoId(), VideoStatus.PROCESSING, now);
        eventPublisher.publish(
                Topics.VIDEO_PROCESSING_STARTED,
                event.videoId().toString(),
                new VideoProcessingStartedEvent(event.videoId(), event.creatorId(), now)
        );

        if (event.durationSec() > 180) {
            videoRepository.updateStatus(event.videoId(), VideoStatus.REJECTED, Instant.now());
            eventPublisher.publish(
                    Topics.VIDEO_REJECTED,
                    event.videoId().toString(),
                    new VideoRejectedEvent(event.videoId(), event.creatorId(), "duration_exceeds_limit", Instant.now())
            );
            return;
        }

        String manifestPath = "processed/" + event.videoId() + "/master.m3u8";
        String posterPath = "processed/" + event.videoId() + "/poster.jpg";
        String manifestContent = """
                #EXTM3U
                #EXT-X-VERSION:3
                #EXT-X-PLAYLIST-TYPE:VOD
                #EXT-X-TARGETDURATION:10
                #EXTINF:10.0,
                segment-000.ts
                #EXT-X-ENDLIST
                """;
        mediaStorageService.putText(manifestPath, manifestContent, "application/vnd.apple.mpegurl");
        mediaStorageService.putBytes("processed/" + event.videoId() + "/segment-000.ts", new byte[] {0x00, 0x01, 0x02}, "video/mp2t");
        mediaStorageService.putBytes(posterPath, "poster".getBytes(), "image/jpeg");

        Instant readyAt = Instant.now();
        videoRepository.markProcessed(event.videoId(), VideoStatus.READY, manifestPath, posterPath, event.durationSec(), readyAt, readyAt);
        videoRepository.addReadyVideo(event.creatorId(), readyAt, event.videoId());
        eventPublisher.publish(
                Topics.VIDEO_PROCESSED,
                event.videoId().toString(),
                new VideoProcessedEvent(
                        event.videoId(),
                        event.creatorId(),
                        VideoStatus.READY,
                        manifestPath,
                        posterPath,
                        event.durationSec(),
                        List.of("hls-360p"),
                        readyAt
                )
        );
    }
}
