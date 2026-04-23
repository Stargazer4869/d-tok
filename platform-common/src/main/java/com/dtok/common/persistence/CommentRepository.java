package com.dtok.common.persistence;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.PreparedStatement;
import com.datastax.oss.driver.api.core.cql.Row;
import com.dtok.common.domain.CommentRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Repository
public class CommentRepository {

    private final CqlSession session;
    private final PreparedStatement insertComment;
    private final PreparedStatement findByVideo;

    public CommentRepository(CqlSession session) {
        this.session = session;
        this.insertComment = session.prepare("INSERT INTO comments_by_video (video_id, created_at, comment_id, user_id, text) VALUES (?, ?, ?, ?, ?)");
        this.findByVideo = session.prepare("SELECT comment_id, video_id, user_id, text, created_at FROM comments_by_video WHERE video_id = ? LIMIT ?");
    }

    public CommentRecord save(UUID videoId, String userId, String text, Instant createdAt) {
        UUID commentId = UUID.randomUUID();
        session.execute(insertComment.bind(videoId, createdAt, commentId, userId, text));
        return new CommentRecord(commentId, videoId, userId, text, createdAt);
    }

    public List<CommentRecord> findByVideo(UUID videoId, int limit) {
        List<CommentRecord> comments = new ArrayList<>();
        for (Row row : session.execute(findByVideo.bind(videoId, limit))) {
            comments.add(map(row));
        }
        return comments;
    }

    private CommentRecord map(Row row) {
        return new CommentRecord(
                row.getUuid("comment_id"),
                row.getUuid("video_id"),
                row.getString("user_id"),
                row.getString("text"),
                row.getInstant("created_at")
        );
    }
}
