package com.dtok.api.service;

import com.dtok.common.domain.CommentRecord;
import com.dtok.common.domain.TelemetryRecord;
import com.dtok.common.domain.UploadSessionRecord;
import com.dtok.common.domain.VideoRecord;
import com.dtok.common.media.MediaStorageService;
import com.dtok.common.messaging.EventPublisher;
import com.dtok.common.persistence.CommentRepository;
import com.dtok.common.persistence.FollowRepository;
import com.dtok.common.persistence.LikeRepository;
import com.dtok.common.persistence.TelemetryRepository;
import com.dtok.common.persistence.UploadSessionRepository;
import com.dtok.common.persistence.VideoRepository;
import com.dtok.common.redis.FeedRedisService;
import com.dtok.contracts.Topics;
import com.dtok.contracts.api.ActionResponse;
import com.dtok.contracts.api.CommentRequest;
import com.dtok.contracts.api.CommentResponse;
import com.dtok.contracts.api.CommentsResponse;
import com.dtok.contracts.api.FinalizeVideoRequest;
import com.dtok.contracts.api.TelemetryBatchRequest;
import com.dtok.contracts.api.TelemetryBatchResponse;
import com.dtok.contracts.api.VideoResponse;
import com.dtok.contracts.events.TelemetryRecordedEvent;
import com.dtok.contracts.events.UserInteractionEvent;
import com.dtok.contracts.events.VideoFinalizedEvent;
import com.dtok.contracts.model.InteractionType;
import com.dtok.contracts.model.UploadSessionStatus;
import com.dtok.contracts.model.VideoStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class VideoService {

    private final UploadSessionRepository uploadSessionRepository;
    private final VideoRepository videoRepository;
    private final CommentRepository commentRepository;
    private final LikeRepository likeRepository;
    private final FollowRepository followRepository;
    private final TelemetryRepository telemetryRepository;
    private final FeedRedisService feedRedisService;
    private final MediaStorageService mediaStorageService;
    private final EventPublisher eventPublisher;
    private final VideoMapper videoMapper;

    public VideoService(
            UploadSessionRepository uploadSessionRepository,
            VideoRepository videoRepository,
            CommentRepository commentRepository,
            LikeRepository likeRepository,
            FollowRepository followRepository,
            TelemetryRepository telemetryRepository,
            FeedRedisService feedRedisService,
            MediaStorageService mediaStorageService,
            EventPublisher eventPublisher,
            VideoMapper videoMapper
    ) {
        this.uploadSessionRepository = uploadSessionRepository;
        this.videoRepository = videoRepository;
        this.commentRepository = commentRepository;
        this.likeRepository = likeRepository;
        this.followRepository = followRepository;
        this.telemetryRepository = telemetryRepository;
        this.feedRedisService = feedRedisService;
        this.mediaStorageService = mediaStorageService;
        this.eventPublisher = eventPublisher;
        this.videoMapper = videoMapper;
    }

    public VideoResponse finalizeVideo(String creatorId, FinalizeVideoRequest request) {
        UploadSessionRecord session = uploadSessionRepository.findById(request.uploadSessionId())
                .orElseThrow(() -> new IllegalArgumentException("upload_session_not_found"));
        if (!session.creatorId().equals(creatorId)) {
            throw new IllegalArgumentException("upload_session_owner_mismatch");
        }
        if (session.status() == UploadSessionStatus.FINALIZED && session.videoId() != null) {
            return getVideo(session.videoId());
        }
        if (!mediaStorageService.objectExists(session.objectKey())) {
            throw new IllegalArgumentException("uploaded_object_not_found");
        }

        Instant now = Instant.now();
        UUID videoId = UUID.randomUUID();
        VideoRecord record = new VideoRecord(
                videoId,
                creatorId,
                session.uploadSessionId(),
                request.title(),
                request.description(),
                VideoStatus.UPLOADED,
                session.objectKey(),
                null,
                null,
                request.durationSec(),
                now,
                now,
                null,
                0,
                0,
                0
        );
        videoRepository.save(record);
        uploadSessionRepository.markFinalized(session.uploadSessionId(), videoId);
        eventPublisher.publish(
                Topics.VIDEO_FINALIZED,
                videoId.toString(),
                new VideoFinalizedEvent(
                        videoId,
                        session.uploadSessionId(),
                        creatorId,
                        session.objectKey(),
                        request.title(),
                        request.description(),
                        request.durationSec(),
                        now
                )
        );
        return videoMapper.toResponse(record);
    }

    public VideoResponse getVideo(UUID videoId) {
        return videoRepository.findById(videoId)
                .map(videoMapper::toResponse)
                .orElseThrow(() -> new IllegalArgumentException("video_not_found"));
    }

    public CommentsResponse getComments(UUID videoId) {
        List<CommentResponse> comments = commentRepository.findByVideo(videoId, 100)
                .stream()
                .map(this::toCommentResponse)
                .toList();
        return new CommentsResponse(comments);
    }

    public ActionResponse likeVideo(String userId, UUID videoId) {
        VideoRecord video = requireVideo(videoId);
        boolean accepted = likeRepository.addLike(userId, videoId, Instant.now());
        if (accepted) {
            publishInteraction(userId, video.creatorId(), videoId, null, InteractionType.LIKE_CREATED);
        }
        return new ActionResponse(accepted);
    }

    public ActionResponse unlikeVideo(String userId, UUID videoId) {
        VideoRecord video = requireVideo(videoId);
        boolean accepted = likeRepository.removeLike(userId, videoId);
        if (accepted) {
            publishInteraction(userId, video.creatorId(), videoId, null, InteractionType.LIKE_REMOVED);
        }
        return new ActionResponse(accepted);
    }

    public CommentResponse addComment(String userId, UUID videoId, CommentRequest request) {
        VideoRecord video = requireVideo(videoId);
        CommentRecord comment = commentRepository.save(videoId, userId, request.text(), Instant.now());
        publishInteraction(userId, video.creatorId(), videoId, comment.commentId(), InteractionType.COMMENT_CREATED);
        return toCommentResponse(comment);
    }

    public ActionResponse followCreator(String userId, String creatorId) {
        boolean accepted = followRepository.follow(userId, creatorId, Instant.now());
        if (accepted) {
            eventPublisher.publish(
                    Topics.USER_INTERACTION,
                    userId + ":" + creatorId + ":follow",
                    new UserInteractionEvent(UUID.randomUUID().toString(), InteractionType.FOLLOW_CREATED, userId, creatorId, null, null, Instant.now())
            );
        }
        return new ActionResponse(accepted);
    }

    public ActionResponse unfollowCreator(String userId, String creatorId) {
        boolean accepted = followRepository.unfollow(userId, creatorId);
        if (accepted) {
            eventPublisher.publish(
                    Topics.USER_INTERACTION,
                    userId + ":" + creatorId + ":unfollow",
                    new UserInteractionEvent(UUID.randomUUID().toString(), InteractionType.FOLLOW_REMOVED, userId, creatorId, null, null, Instant.now())
            );
        }
        return new ActionResponse(accepted);
    }

    public TelemetryBatchResponse recordTelemetry(String userId, TelemetryBatchRequest request) {
        boolean accepted = feedRedisService.acquireTelemetryBatch(request.batchId());
        if (!accepted) {
            return new TelemetryBatchResponse(request.batchId(), true, 0);
        }
        Instant recordedAt = Instant.now();
        for (var event : request.events()) {
            TelemetryRecord record = new TelemetryRecord(
                    event.eventId(),
                    request.batchId(),
                    userId,
                    event.videoId(),
                    event.type(),
                    event.sessionId(),
                    event.clientTs(),
                    event.positionMs(),
                    event.watchMs(),
                    event.feedRequestId(),
                    event.rankPos(),
                    recordedAt
            );
            telemetryRepository.save(record);
            if (event.type() == com.dtok.contracts.model.TelemetryEventType.PLAY) {
                videoRepository.applyCounterDelta(event.videoId(), 0, 0, 1, recordedAt);
            }
            eventPublisher.publish(
                    Topics.TELEMETRY_RECORDED,
                    event.eventId(),
                    new TelemetryRecordedEvent(
                            event.eventId(),
                            request.batchId(),
                            userId,
                            event.videoId(),
                            event.type(),
                            event.sessionId(),
                            event.clientTs(),
                            event.positionMs(),
                            event.watchMs(),
                            event.feedRequestId(),
                            event.rankPos(),
                            recordedAt
                    )
            );
        }
        return new TelemetryBatchResponse(request.batchId(), false, request.events().size());
    }

    private VideoRecord requireVideo(UUID videoId) {
        return videoRepository.findById(videoId)
                .orElseThrow(() -> new IllegalArgumentException("video_not_found"));
    }

    private void publishInteraction(String userId, String creatorId, UUID videoId, UUID commentId, InteractionType type) {
        eventPublisher.publish(
                Topics.USER_INTERACTION,
                userId + ":" + videoId + ":" + type.name(),
                new UserInteractionEvent(
                        UUID.randomUUID().toString(),
                        type,
                        userId,
                        creatorId,
                        videoId,
                        commentId,
                        Instant.now()
                )
        );
    }

    private CommentResponse toCommentResponse(CommentRecord commentRecord) {
        return new CommentResponse(
                commentRecord.commentId(),
                commentRecord.userId(),
                commentRecord.text(),
                commentRecord.createdAt()
        );
    }
}
