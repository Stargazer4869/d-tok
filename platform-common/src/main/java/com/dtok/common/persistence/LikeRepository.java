package com.dtok.common.persistence;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.PreparedStatement;
import com.datastax.oss.driver.api.core.cql.Row;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.UUID;

@Repository
public class LikeRepository {

    private final CqlSession session;
    private final PreparedStatement insertLike;
    private final PreparedStatement selectLike;
    private final PreparedStatement deleteLike;

    public LikeRepository(CqlSession session) {
        this.session = session;
        this.insertLike = session.prepare("INSERT INTO likes_by_user (user_id, video_id, created_at) VALUES (?, ?, ?) IF NOT EXISTS");
        this.selectLike = session.prepare("SELECT video_id FROM likes_by_user WHERE user_id = ? AND video_id = ?");
        this.deleteLike = session.prepare("DELETE FROM likes_by_user WHERE user_id = ? AND video_id = ?");
    }

    public boolean addLike(String userId, UUID videoId, Instant createdAt) {
        Row row = session.execute(insertLike.bind(userId, videoId, createdAt)).one();
        return row != null && row.getBoolean("[applied]");
    }

    public boolean removeLike(String userId, UUID videoId) {
        Row existing = session.execute(selectLike.bind(userId, videoId)).one();
        if (existing == null) {
            return false;
        }
        session.execute(deleteLike.bind(userId, videoId));
        return true;
    }
}
