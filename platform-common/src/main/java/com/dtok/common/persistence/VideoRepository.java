package com.dtok.common.persistence;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.PreparedStatement;
import com.datastax.oss.driver.api.core.cql.Row;
import com.dtok.common.domain.VideoRecord;
import com.dtok.contracts.model.VideoStatus;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class VideoRepository {

    private final CqlSession session;
    private final PreparedStatement insertVideo;
    private final PreparedStatement findVideoById;
    private final PreparedStatement updateStatus;
    private final PreparedStatement updateProcessed;
    private final PreparedStatement insertReadyByCreator;
    private final PreparedStatement selectReadyByCreator;
    private final PreparedStatement insertReadyGlobal;
    private final PreparedStatement selectReadyGlobal;
    private final PreparedStatement updateCounters;

    public VideoRepository(CqlSession session) {
        this.session = session;
        this.insertVideo = session.prepare(
                "INSERT INTO videos (video_id, creator_id, upload_session_id, title, description, status, object_key, manifest_path, poster_path, duration_sec, created_at, updated_at, ready_at, like_count, comment_count, view_count) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
        );
        this.findVideoById = session.prepare(
                "SELECT video_id, creator_id, upload_session_id, title, description, status, object_key, manifest_path, poster_path, duration_sec, created_at, updated_at, ready_at, like_count, comment_count, view_count " +
                        "FROM videos WHERE video_id = ?"
        );
        this.updateStatus = session.prepare("UPDATE videos SET status = ?, updated_at = ? WHERE video_id = ?");
        this.updateProcessed = session.prepare(
                "UPDATE videos SET status = ?, manifest_path = ?, poster_path = ?, duration_sec = ?, ready_at = ?, updated_at = ? WHERE video_id = ?"
        );
        this.insertReadyByCreator = session.prepare(
                "INSERT INTO videos_by_creator_ready (creator_id, ready_at, video_id) VALUES (?, ?, ?)"
        );
        this.selectReadyByCreator = session.prepare(
                "SELECT video_id FROM videos_by_creator_ready WHERE creator_id = ? LIMIT ?"
        );
        this.insertReadyGlobal = session.prepare(
                "INSERT INTO videos_by_ready (bucket, ready_at, video_id) VALUES (?, ?, ?)"
        );
        this.selectReadyGlobal = session.prepare(
                "SELECT video_id FROM videos_by_ready WHERE bucket = ? LIMIT ?"
        );
        this.updateCounters = session.prepare(
                "UPDATE videos SET like_count = ?, comment_count = ?, view_count = ?, updated_at = ? WHERE video_id = ?"
        );
    }

    public void save(VideoRecord record) {
        session.execute(insertVideo.bind(
                record.videoId(),
                record.creatorId(),
                record.uploadSessionId(),
                record.title(),
                record.description(),
                record.status().name(),
                record.objectKey(),
                record.manifestPath(),
                record.posterPath(),
                record.durationSec(),
                record.createdAt(),
                record.updatedAt(),
                record.readyAt(),
                record.likeCount(),
                record.commentCount(),
                record.viewCount()
        ));
    }

    public Optional<VideoRecord> findById(UUID videoId) {
        Row row = session.execute(findVideoById.bind(videoId)).one();
        if (row == null) {
            return Optional.empty();
        }
        return Optional.of(map(row));
    }

    public void updateStatus(UUID videoId, VideoStatus status, Instant updatedAt) {
        session.execute(updateStatus.bind(status.name(), updatedAt, videoId));
    }

    public void markProcessed(UUID videoId, VideoStatus status, String manifestPath, String posterPath, int durationSec, Instant readyAt, Instant updatedAt) {
        session.execute(updateProcessed.bind(status.name(), manifestPath, posterPath, durationSec, readyAt, updatedAt, videoId));
    }

    public void addReadyVideo(String creatorId, Instant readyAt, UUID videoId) {
        session.execute(insertReadyByCreator.bind(creatorId, readyAt, videoId));
        session.execute(insertReadyGlobal.bind("GLOBAL", readyAt, videoId));
    }

    public List<UUID> findReadyVideoIdsByCreator(String creatorId, int limit) {
        List<UUID> ids = new ArrayList<>();
        for (Row row : session.execute(selectReadyByCreator.bind(creatorId, limit))) {
            ids.add(row.getUuid("video_id"));
        }
        return ids;
    }

    public List<UUID> findReadyVideoIds(int limit) {
        List<UUID> ids = new ArrayList<>();
        for (Row row : session.execute(selectReadyGlobal.bind("GLOBAL", limit))) {
            ids.add(row.getUuid("video_id"));
        }
        return ids;
    }

    public Optional<VideoRecord> applyCounterDelta(UUID videoId, long likeDelta, long commentDelta, long viewDelta, Instant updatedAt) {
        Optional<VideoRecord> current = findById(videoId);
        if (current.isEmpty()) {
            return Optional.empty();
        }
        VideoRecord record = current.get();
        long nextLikes = Math.max(0, record.likeCount() + likeDelta);
        long nextComments = Math.max(0, record.commentCount() + commentDelta);
        long nextViews = Math.max(0, record.viewCount() + viewDelta);
        session.execute(updateCounters.bind(nextLikes, nextComments, nextViews, updatedAt, videoId));
        return findById(videoId);
    }

    private VideoRecord map(Row row) {
        return new VideoRecord(
                row.getUuid("video_id"),
                row.getString("creator_id"),
                row.getUuid("upload_session_id"),
                row.getString("title"),
                row.getString("description"),
                VideoStatus.valueOf(row.getString("status")),
                row.getString("object_key"),
                row.getString("manifest_path"),
                row.getString("poster_path"),
                row.getInt("duration_sec"),
                row.getInstant("created_at"),
                row.getInstant("updated_at"),
                row.getInstant("ready_at"),
                row.getLong("like_count"),
                row.getLong("comment_count"),
                row.getLong("view_count")
        );
    }
}
