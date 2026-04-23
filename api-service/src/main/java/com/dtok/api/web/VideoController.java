package com.dtok.api.web;

import com.dtok.api.service.UploadService;
import com.dtok.api.service.VideoService;
import com.dtok.contracts.api.ActionResponse;
import com.dtok.contracts.api.CommentRequest;
import com.dtok.contracts.api.CommentResponse;
import com.dtok.contracts.api.CommentsResponse;
import com.dtok.contracts.api.FinalizeVideoRequest;
import com.dtok.contracts.api.TelemetryBatchRequest;
import com.dtok.contracts.api.TelemetryBatchResponse;
import com.dtok.contracts.api.UploadSessionRequest;
import com.dtok.contracts.api.UploadSessionResponse;
import com.dtok.contracts.api.VideoResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping
public class VideoController {

    private final UploadService uploadService;
    private final VideoService videoService;

    public VideoController(UploadService uploadService, VideoService videoService) {
        this.uploadService = uploadService;
        this.videoService = videoService;
    }

    @PostMapping("/videos/uploads")
    public UploadSessionResponse createUploadSession(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody UploadSessionRequest request
    ) throws Exception {
        return uploadService.createUploadSession(userId, request);
    }

    @PostMapping("/videos")
    public VideoResponse finalizeVideo(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody FinalizeVideoRequest request
    ) {
        return videoService.finalizeVideo(userId, request);
    }

    @GetMapping("/videos/{videoId}")
    public VideoResponse getVideo(@PathVariable("videoId") UUID videoId) {
        return videoService.getVideo(videoId);
    }

    @GetMapping("/videos/{videoId}/comments")
    public CommentsResponse getComments(@PathVariable("videoId") UUID videoId) {
        return videoService.getComments(videoId);
    }

    @PostMapping("/videos/{videoId}/like")
    public ActionResponse like(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable("videoId") UUID videoId
    ) {
        return videoService.likeVideo(userId, videoId);
    }

    @DeleteMapping("/videos/{videoId}/like")
    public ActionResponse unlike(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable("videoId") UUID videoId
    ) {
        return videoService.unlikeVideo(userId, videoId);
    }

    @PostMapping("/videos/{videoId}/comments")
    public CommentResponse comment(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable("videoId") UUID videoId,
            @Valid @RequestBody CommentRequest request
    ) {
        return videoService.addComment(userId, videoId, request);
    }

    @PostMapping("/users/{creatorId}/follow")
    public ActionResponse follow(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable("creatorId") String creatorId
    ) {
        return videoService.followCreator(userId, creatorId);
    }

    @DeleteMapping("/users/{creatorId}/follow")
    public ActionResponse unfollow(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable("creatorId") String creatorId
    ) {
        return videoService.unfollowCreator(userId, creatorId);
    }

    @PostMapping("/telemetry/events")
    public TelemetryBatchResponse recordTelemetry(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody TelemetryBatchRequest request
    ) {
        return videoService.recordTelemetry(userId, request);
    }
}
