package com.dtok.feed.service;

import com.dtok.common.domain.VideoRecord;
import com.dtok.common.media.MediaStorageService;
import com.dtok.common.persistence.FollowRepository;
import com.dtok.common.persistence.VideoRepository;
import com.dtok.common.redis.FeedRedisService;
import com.dtok.contracts.api.FeedItem;
import com.dtok.contracts.api.FeedResponse;
import com.dtok.contracts.api.VideoPlaybackInfo;
import com.dtok.contracts.model.FeedMode;
import com.dtok.contracts.model.VideoStatus;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FeedQueryService {

    private final FeedRedisService feedRedisService;
    private final FollowRepository followRepository;
    private final VideoRepository videoRepository;
    private final MediaStorageService mediaStorageService;

    public FeedQueryService(
            FeedRedisService feedRedisService,
            FollowRepository followRepository,
            VideoRepository videoRepository,
            MediaStorageService mediaStorageService
    ) {
        this.feedRedisService = feedRedisService;
        this.followRepository = followRepository;
        this.videoRepository = videoRepository;
        this.mediaStorageService = mediaStorageService;
    }

    public FeedResponse getFeed(String userId, FeedMode mode, String cursor, int limit) {
        int offset = decodeCursor(cursor);
        String feedRequestId = UUID.randomUUID().toString();
        List<FeedItem> items = switch (mode) {
            case FOLLOWING -> followingFeed(userId, offset, limit);
            case FOR_YOU -> forYouFeed(userId, offset, limit);
        };
        String nextCursor = items.size() < limit ? null : Integer.toString(offset + Math.max(items.size(), limit));
        return new FeedResponse(feedRequestId, items, nextCursor);
    }

    private List<FeedItem> forYouFeed(String userId, int offset, int limit) {
        Map<String, Double> affinity = feedRedisService.creatorAffinity(userId);
        Set<ZSetOperations.TypedTuple<String>> tuples = feedRedisService.globalCandidates(offset, offset + (limit * 8L));
        Map<UUID, Double> candidateScores = new LinkedHashMap<>();
        if (tuples != null) {
            for (var tuple : tuples) {
                if (tuple.getValue() == null) {
                    continue;
                }
                UUID videoId = UUID.fromString(tuple.getValue());
                if (feedRedisService.isSkipped(userId, videoId) || feedRedisService.isSeen(userId, videoId)) {
                    continue;
                }
                double baseScore = tuple.getScore() == null ? 0 : tuple.getScore();
                VideoRecord video = videoRepository.findById(videoId).orElse(null);
                if (video == null || video.status() != VideoStatus.READY) {
                    continue;
                }
                double personalized = baseScore + (affinity.getOrDefault(video.creatorId(), 0.0) * 1_000.0d);
                candidateScores.put(videoId, personalized);
            }
        }
        mergeFallbackReadyCandidates(userId, affinity, limit, candidateScores);
        return candidateScores.entrySet().stream()
                .sorted(Map.Entry.<UUID, Double>comparingByValue(Comparator.reverseOrder()))
                .limit(limit)
                .map(entry -> toFeedItem(videoRepository.findById(entry.getKey()).orElseThrow()))
                .toList();
    }

    private List<FeedItem> followingFeed(String userId, int offset, int limit) {
        Set<String> creatorIds = followRepository.findCreatorsByUser(userId);
        if (creatorIds.isEmpty()) {
            return List.of();
        }
        Map<UUID, Double> merged = new HashMap<>();
        for (String creatorId : creatorIds) {
            Set<ZSetOperations.TypedTuple<String>> tuples = feedRedisService.creatorCandidates(creatorId, 0, limit * 4L);
            if (tuples == null) {
                tuples = Set.of();
            }
            for (var tuple : tuples) {
                if (tuple.getValue() == null) {
                    continue;
                }
                merged.put(UUID.fromString(tuple.getValue()), tuple.getScore() == null ? 0 : tuple.getScore());
            }
            for (UUID videoId : videoRepository.findReadyVideoIdsByCreator(creatorId, limit * 3)) {
                merged.putIfAbsent(videoId, videoRepository.findById(videoId)
                        .map(video -> video.readyAt() == null ? 0.0d : (double) video.readyAt().toEpochMilli())
                        .orElse(0.0d));
            }
        }
        List<UUID> orderedIds = merged.entrySet().stream()
                .sorted(Map.Entry.<UUID, Double>comparingByValue(Comparator.reverseOrder()))
                .skip(offset)
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
        List<FeedItem> items = new ArrayList<>();
        for (UUID videoId : orderedIds) {
            VideoRecord video = videoRepository.findById(videoId).orElse(null);
            if (video == null || video.status() != VideoStatus.READY) {
                continue;
            }
            items.add(toFeedItem(video));
        }
        return items;
    }

    private FeedItem toFeedItem(VideoRecord video) {
        return new FeedItem(
                video.videoId(),
                video.creatorId(),
                video.title(),
                video.description(),
                new VideoPlaybackInfo(
                        mediaStorageService.resolvePublicUrl(video.manifestPath()),
                        mediaStorageService.resolvePublicUrl(video.posterPath()),
                        video.durationSec(),
                        video.status(),
                        List.of("hls-360p")
                ),
                video.likeCount(),
                video.commentCount(),
                video.viewCount()
        );
    }

    private void mergeFallbackReadyCandidates(
            String userId,
            Map<String, Double> affinity,
            int limit,
            Map<UUID, Double> candidateScores
    ) {
        for (UUID videoId : videoRepository.findReadyVideoIds(limit * 3)) {
            if (candidateScores.containsKey(videoId) || feedRedisService.isSkipped(userId, videoId) || feedRedisService.isSeen(userId, videoId)) {
                continue;
            }
            VideoRecord video = videoRepository.findById(videoId).orElse(null);
            if (video == null || video.status() != VideoStatus.READY) {
                continue;
            }
            double baseScore = video.readyAt() == null ? 0.0d : video.readyAt().toEpochMilli();
            double personalized = baseScore + (affinity.getOrDefault(video.creatorId(), 0.0) * 1_000.0d);
            candidateScores.put(videoId, personalized);
        }
    }

    private int decodeCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(cursor);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }
}
