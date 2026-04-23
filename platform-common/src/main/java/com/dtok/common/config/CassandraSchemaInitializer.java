package com.dtok.common.config;

import com.datastax.oss.driver.api.core.CqlSession;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class CassandraSchemaInitializer {

    private final CqlSession adminSession;
    private final AppCassandraProperties properties;
    private final AtomicBoolean initialized = new AtomicBoolean(false);

    public CassandraSchemaInitializer(@Qualifier("adminCqlSession") CqlSession adminSession, AppCassandraProperties properties) {
        this.adminSession = adminSession;
        this.properties = properties;
    }

    public void initialize() {
        if (!initialized.compareAndSet(false, true)) {
            return;
        }

        List<String> statements = List.of(
                "CREATE KEYSPACE IF NOT EXISTS " + properties.keyspace() + " WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}",
                "CREATE TABLE IF NOT EXISTS " + properties.keyspace() + ".upload_sessions (" +
                        "upload_session_id uuid PRIMARY KEY, " +
                        "creator_id text, " +
                        "object_key text, " +
                        "status text, " +
                        "video_id uuid, " +
                        "created_at timestamp)",
                "CREATE TABLE IF NOT EXISTS " + properties.keyspace() + ".videos (" +
                        "video_id uuid PRIMARY KEY, " +
                        "creator_id text, " +
                        "upload_session_id uuid, " +
                        "title text, " +
                        "description text, " +
                        "status text, " +
                        "object_key text, " +
                        "manifest_path text, " +
                        "poster_path text, " +
                        "duration_sec int, " +
                        "created_at timestamp, " +
                        "updated_at timestamp, " +
                        "ready_at timestamp, " +
                        "like_count bigint, " +
                        "comment_count bigint, " +
                        "view_count bigint)",
                "CREATE TABLE IF NOT EXISTS " + properties.keyspace() + ".videos_by_creator_ready (" +
                        "creator_id text, " +
                        "ready_at timestamp, " +
                        "video_id uuid, " +
                        "PRIMARY KEY ((creator_id), ready_at, video_id)) " +
                        "WITH CLUSTERING ORDER BY (ready_at DESC, video_id ASC)",
                "CREATE TABLE IF NOT EXISTS " + properties.keyspace() + ".videos_by_ready (" +
                        "bucket text, " +
                        "ready_at timestamp, " +
                        "video_id uuid, " +
                        "PRIMARY KEY ((bucket), ready_at, video_id)) " +
                        "WITH CLUSTERING ORDER BY (ready_at DESC, video_id ASC)",
                "CREATE TABLE IF NOT EXISTS " + properties.keyspace() + ".comments_by_video (" +
                        "video_id uuid, " +
                        "created_at timestamp, " +
                        "comment_id uuid, " +
                        "user_id text, " +
                        "text text, " +
                        "PRIMARY KEY ((video_id), created_at, comment_id)) " +
                        "WITH CLUSTERING ORDER BY (created_at DESC, comment_id ASC)",
                "CREATE TABLE IF NOT EXISTS " + properties.keyspace() + ".follows_by_user (" +
                        "user_id text, " +
                        "creator_id text, " +
                        "created_at timestamp, " +
                        "PRIMARY KEY ((user_id), creator_id))",
                "CREATE TABLE IF NOT EXISTS " + properties.keyspace() + ".followers_by_creator (" +
                        "creator_id text, " +
                        "user_id text, " +
                        "created_at timestamp, " +
                        "PRIMARY KEY ((creator_id), user_id))",
                "CREATE TABLE IF NOT EXISTS " + properties.keyspace() + ".likes_by_user (" +
                        "user_id text, " +
                        "video_id uuid, " +
                        "created_at timestamp, " +
                        "PRIMARY KEY ((user_id), video_id))",
                "CREATE TABLE IF NOT EXISTS " + properties.keyspace() + ".telemetry_events (" +
                        "event_id text PRIMARY KEY, " +
                        "batch_id text, " +
                        "user_id text, " +
                        "video_id uuid, " +
                        "event_type text, " +
                        "session_id text, " +
                        "client_ts timestamp, " +
                        "position_ms bigint, " +
                        "watch_ms bigint, " +
                        "feed_request_id text, " +
                        "rank_pos int, " +
                        "created_at timestamp)"
        );

        statements.forEach(adminSession::execute);
    }
}
