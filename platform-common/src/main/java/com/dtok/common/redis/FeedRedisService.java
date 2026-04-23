package com.dtok.common.redis;

import org.springframework.data.redis.connection.RedisZSetCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FeedRedisService {

    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(4);
    private final StringRedisTemplate redisTemplate;

    public FeedRedisService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean acquireTelemetryBatch(String batchId) {
        Boolean acquired = redisTemplate.opsForValue().setIfAbsent("idempotency:telemetry:" + batchId, "1", IDEMPOTENCY_TTL);
        return Boolean.TRUE.equals(acquired);
    }

    public void addToGlobalFeed(UUID videoId, double score) {
        redisTemplate.opsForZSet().add("feed:global", videoId.toString(), score);
    }

    public void addToCreatorFeed(String creatorId, UUID videoId, double score) {
        redisTemplate.opsForZSet().add("feed:creator:" + creatorId, videoId.toString(), score);
    }

    public void incrementGlobalScore(UUID videoId, double delta) {
        redisTemplate.opsForZSet().incrementScore("feed:global", videoId.toString(), delta);
    }

    public Set<ZSetOperations.TypedTuple<String>> globalCandidates(long start, long end) {
        return redisTemplate.opsForZSet().reverseRangeWithScores("feed:global", start, end);
    }

    public Set<ZSetOperations.TypedTuple<String>> creatorCandidates(String creatorId, long start, long end) {
        return redisTemplate.opsForZSet().reverseRangeWithScores("feed:creator:" + creatorId, start, end);
    }

    public void markSeen(String userId, UUID videoId) {
        redisTemplate.opsForSet().add("user:" + userId + ":seen", videoId.toString());
        redisTemplate.expire("user:" + userId + ":seen", Duration.ofDays(3));
    }

    public boolean isSeen(String userId, UUID videoId) {
        return Boolean.TRUE.equals(redisTemplate.opsForSet().isMember("user:" + userId + ":seen", videoId.toString()));
    }

    public void markSkipped(String userId, UUID videoId) {
        redisTemplate.opsForSet().add("user:" + userId + ":skipped", videoId.toString());
        redisTemplate.expire("user:" + userId + ":skipped", Duration.ofHours(12));
    }

    public boolean isSkipped(String userId, UUID videoId) {
        return Boolean.TRUE.equals(redisTemplate.opsForSet().isMember("user:" + userId + ":skipped", videoId.toString()));
    }

    public void incrementCreatorAffinity(String userId, String creatorId, double delta) {
        redisTemplate.opsForHash().increment("user:" + userId + ":creator-affinity", creatorId, delta);
        redisTemplate.expire("user:" + userId + ":creator-affinity", Duration.ofDays(30));
    }

    public Map<String, Double> creatorAffinity(String userId) {
        return redisTemplate.opsForHash().entries("user:" + userId + ":creator-affinity")
                .entrySet()
                .stream()
                .collect(Collectors.toMap(
                        entry -> entry.getKey().toString(),
                        entry -> Double.parseDouble(entry.getValue().toString())
                ));
    }
}
