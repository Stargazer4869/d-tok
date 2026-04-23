package com.dtok.feature.service;

import com.dtok.common.domain.VideoRecord;
import com.dtok.common.messaging.EventPublisher;
import com.dtok.common.persistence.VideoRepository;
import com.dtok.common.redis.FeedRedisService;
import com.dtok.contracts.Topics;
import com.dtok.contracts.events.CounterUpdatedEvent;
import com.dtok.contracts.events.FeedFeaturesUpdatedEvent;
import com.dtok.contracts.events.TelemetryRecordedEvent;
import com.dtok.contracts.events.UserInteractionEvent;
import com.dtok.contracts.events.VideoProcessedEvent;
import com.dtok.contracts.model.InteractionType;
import com.dtok.contracts.model.TelemetryEventType;
import com.dtok.contracts.model.VideoStatus;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
public class FeatureAggregationListener {

    private final FeedRedisService feedRedisService;
    private final VideoRepository videoRepository;
    private final EventPublisher eventPublisher;

    public FeatureAggregationListener(
            FeedRedisService feedRedisService,
            VideoRepository videoRepository,
            EventPublisher eventPublisher
    ) {
        this.feedRedisService = feedRedisService;
        this.videoRepository = videoRepository;
        this.eventPublisher = eventPublisher;
    }

    @KafkaListener(topics = Topics.VIDEO_PROCESSED, groupId = "feature-worker")
    public void onVideoProcessed(VideoProcessedEvent event) {
        if (event.status() != VideoStatus.READY) {
            return;
        }
        double score = event.readyAt().toEpochMilli();
        feedRedisService.addToGlobalFeed(event.videoId(), score);
        feedRedisService.addToCreatorFeed(event.creatorId(), event.videoId(), score);
    }

    @KafkaListener(topics = Topics.USER_INTERACTION, groupId = "feature-worker")
    public void onUserInteraction(UserInteractionEvent event) {
        Instant now = Instant.now();
        switch (event.type()) {
            case LIKE_CREATED -> applyDelta(event.videoId(), 1, 0, 0, now);
            case LIKE_REMOVED -> applyDelta(event.videoId(), -1, 0, 0, now);
            case COMMENT_CREATED -> applyDelta(event.videoId(), 0, 1, 0, now);
            case FOLLOW_CREATED -> {
                if (event.creatorId() != null) {
                    feedRedisService.incrementCreatorAffinity(event.userId(), event.creatorId(), 5.0d);
                }
            }
            case FOLLOW_REMOVED -> {
            }
        }
        if (event.videoId() != null && event.creatorId() != null) {
            double affinityDelta = switch (event.type()) {
                case LIKE_CREATED -> 3.0d;
                case LIKE_REMOVED -> -2.0d;
                case COMMENT_CREATED -> 2.0d;
                default -> 0.0d;
            };
            if (affinityDelta != 0.0d) {
                feedRedisService.incrementCreatorAffinity(event.userId(), event.creatorId(), affinityDelta);
            }
        }
    }

    @KafkaListener(topics = Topics.TELEMETRY_RECORDED, groupId = "feature-worker")
    public void onTelemetry(TelemetryRecordedEvent event) {
        VideoRecord video = videoRepository.findById(event.videoId()).orElse(null);
        if (video == null) {
            return;
        }
        feedRedisService.markSeen(event.userId(), event.videoId());
        double affinityDelta = 0.0d;
        double scoreDelta = 0.0d;
        if (event.type() == TelemetryEventType.PLAY) {
            scoreDelta += 50.0d;
        }
        if (event.type() == TelemetryEventType.COMPLETE) {
            affinityDelta += 2.0d;
            scoreDelta += 100.0d;
        }
        if (event.type() == TelemetryEventType.REWATCH) {
            affinityDelta += 3.0d;
            scoreDelta += 150.0d;
        }
        if (event.type() == TelemetryEventType.SKIP || (event.type() == TelemetryEventType.SWIPE_NEXT && event.watchMs() < 3_000)) {
            feedRedisService.markSkipped(event.userId(), event.videoId());
            affinityDelta -= 1.5d;
            scoreDelta -= 50.0d;
        }
        if (affinityDelta != 0.0d) {
            feedRedisService.incrementCreatorAffinity(event.userId(), video.creatorId(), affinityDelta);
            eventPublisher.publish(
                    Topics.FEED_FEATURES_UPDATED,
                    event.userId() + ":" + event.videoId(),
                    new FeedFeaturesUpdatedEvent(event.userId(), event.videoId(), Instant.now())
            );
        }
        if (scoreDelta != 0.0d) {
            feedRedisService.incrementGlobalScore(event.videoId(), scoreDelta);
            feedRedisService.addToCreatorFeed(video.creatorId(), event.videoId(), event.recordedAt().toEpochMilli() + scoreDelta);
        }
    }

    private void applyDelta(UUID videoId, long likes, long comments, long views, Instant now) {
        var updated = videoRepository.applyCounterDelta(videoId, likes, comments, views, now);
        updated.ifPresent(video -> {
            eventPublisher.publish(
                    Topics.COUNTER_UPDATED,
                    videoId.toString(),
                    new CounterUpdatedEvent(video.videoId(), video.likeCount(), video.commentCount(), video.viewCount(), now)
            );
            double scoreBoost = (likes * 75.0d) + (comments * 60.0d) + (views * 20.0d);
            if (scoreBoost != 0.0d) {
                feedRedisService.incrementGlobalScore(videoId, scoreBoost);
            }
        });
    }
}
