package com.dtok.common.persistence;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.PreparedStatement;
import com.dtok.common.domain.TelemetryRecord;
import org.springframework.stereotype.Repository;

@Repository
public class TelemetryRepository {

    private final PreparedStatement insertTelemetry;

    public TelemetryRepository(CqlSession session) {
        this.insertTelemetry = session.prepare(
                "INSERT INTO telemetry_events (event_id, batch_id, user_id, video_id, event_type, session_id, client_ts, position_ms, watch_ms, feed_request_id, rank_pos, created_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
        );
        this.session = session;
    }

    private final CqlSession session;

    public void save(TelemetryRecord record) {
        session.execute(insertTelemetry.bind(
                record.eventId(),
                record.batchId(),
                record.userId(),
                record.videoId(),
                record.eventType().name(),
                record.sessionId(),
                record.clientTs(),
                record.positionMs(),
                record.watchMs(),
                record.feedRequestId(),
                record.rankPos(),
                record.createdAt()
        ));
    }
}
