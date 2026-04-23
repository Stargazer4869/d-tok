package com.dtok.common.persistence;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.PreparedStatement;
import com.datastax.oss.driver.api.core.cql.Row;
import com.dtok.common.domain.UploadSessionRecord;
import com.dtok.contracts.model.UploadSessionStatus;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class UploadSessionRepository {

    private final CqlSession session;
    private final PreparedStatement insertSession;
    private final PreparedStatement findById;
    private final PreparedStatement markFinalized;

    public UploadSessionRepository(CqlSession session) {
        this.session = session;
        this.insertSession = session.prepare(
                "INSERT INTO upload_sessions (upload_session_id, creator_id, object_key, status, video_id, created_at) VALUES (?, ?, ?, ?, ?, ?)"
        );
        this.findById = session.prepare(
                "SELECT upload_session_id, creator_id, object_key, status, video_id, created_at FROM upload_sessions WHERE upload_session_id = ?"
        );
        this.markFinalized = session.prepare(
                "UPDATE upload_sessions SET status = ?, video_id = ? WHERE upload_session_id = ?"
        );
    }

    public void save(UploadSessionRecord record) {
        session.execute(insertSession.bind(
                record.uploadSessionId(),
                record.creatorId(),
                record.objectKey(),
                record.status().name(),
                record.videoId(),
                record.createdAt()
        ));
    }

    public Optional<UploadSessionRecord> findById(UUID uploadSessionId) {
        Row row = session.execute(findById.bind(uploadSessionId)).one();
        if (row == null) {
            return Optional.empty();
        }
        return Optional.of(map(row));
    }

    public void markFinalized(UUID uploadSessionId, UUID videoId) {
        session.execute(markFinalized.bind(UploadSessionStatus.FINALIZED.name(), videoId, uploadSessionId));
    }

    private UploadSessionRecord map(Row row) {
        return new UploadSessionRecord(
                row.getUuid("upload_session_id"),
                row.getString("creator_id"),
                row.getString("object_key"),
                UploadSessionStatus.valueOf(row.getString("status")),
                row.getUuid("video_id"),
                row.getInstant("created_at")
        );
    }
}
