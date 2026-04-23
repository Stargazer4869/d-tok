package com.dtok.integration;

import com.dtok.api.ApiServiceApplication;
import com.dtok.contracts.api.ActionResponse;
import com.dtok.contracts.api.CommentRequest;
import com.dtok.contracts.api.CommentResponse;
import com.dtok.contracts.api.CommentsResponse;
import com.dtok.contracts.api.FeedResponse;
import com.dtok.contracts.api.FinalizeVideoRequest;
import com.dtok.contracts.api.TelemetryBatchRequest;
import com.dtok.contracts.api.TelemetryBatchResponse;
import com.dtok.contracts.api.TelemetryEventInput;
import com.dtok.contracts.api.UploadSessionRequest;
import com.dtok.contracts.api.UploadSessionResponse;
import com.dtok.contracts.api.VideoResponse;
import com.dtok.contracts.model.TelemetryEventType;
import com.dtok.contracts.model.VideoStatus;
import com.dtok.feature.FeatureWorkerApplication;
import com.dtok.feed.FeedServiceApplication;
import com.dtok.media.MediaWorkerApplication;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.containers.CassandraContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlatformE2EIT {

    private static final DockerImageName CASSANDRA_IMAGE = DockerImageName.parse("cassandra:4.1.6");
    private static final DockerImageName REDIS_IMAGE = DockerImageName.parse("redis/redis-stack:latest");
    private static final DockerImageName KAFKA_IMAGE = DockerImageName.parse("confluentinc/cp-kafka:7.7.1");
    private static final DockerImageName MINIO_IMAGE = DockerImageName.parse("quay.io/minio/minio:RELEASE.2024-10-02T17-50-41Z");

    static final CassandraContainer<?> cassandra = new CassandraContainer<>(CASSANDRA_IMAGE);

    static final GenericContainer<?> redis = new GenericContainer<>(REDIS_IMAGE)
            .withExposedPorts(6379);

    static final KafkaContainer kafka = new KafkaContainer(KAFKA_IMAGE);

    static final GenericContainer<?> minio = new GenericContainer<>(MINIO_IMAGE)
            .withEnv("MINIO_ROOT_USER", "minio")
            .withEnv("MINIO_ROOT_PASSWORD", "minio123")
            .withCommand("server", "/data", "--console-address", ":9001")
            .withExposedPorts(9000, 9001);

    private ConfigurableApplicationContext apiContext;
    private ConfigurableApplicationContext feedContext;
    private ConfigurableApplicationContext mediaContext;
    private ConfigurableApplicationContext featureContext;
    private String apiBaseUrl;
    private String feedBaseUrl;

    @BeforeAll
    void setUp() throws Exception {
        configureTestcontainersForPodman();
        cassandra.start();
        redis.start();
        kafka.start();
        minio.start();

        createBucket();

        String kafkaBootstrap = kafka.getBootstrapServers().replace("PLAINTEXT://", "");
        List<String> sharedArgs = List.of(
                "--app.cassandra.host=" + cassandra.getHost(),
                "--app.cassandra.port=" + cassandra.getMappedPort(9042),
                "--app.cassandra.datacenter=datacenter1",
                "--app.cassandra.keyspace=dtok",
                "--spring.data.redis.host=" + redis.getHost(),
                "--spring.data.redis.port=" + redis.getMappedPort(6379),
                "--spring.kafka.bootstrap-servers=" + kafkaBootstrap,
                "--app.media.endpoint=http://" + minio.getHost() + ":" + minio.getMappedPort(9000),
                "--app.media.access-key=minio",
                "--app.media.secret-key=minio123",
                "--app.media.bucket=dtok-media",
                "--app.media.public-base-url=http://" + minio.getHost() + ":" + minio.getMappedPort(9000) + "/dtok-media",
                "--app.media.cdn-base-url=https://cdn.local/dtok-media"
        );
        sharedArgs.forEach(this::applySystemProperty);
        System.setProperty("server.port", "0");

        mediaContext = new SpringApplicationBuilder(MediaWorkerApplication.class)
                .run(sharedArgs.toArray(String[]::new));
        featureContext = new SpringApplicationBuilder(FeatureWorkerApplication.class)
                .run(sharedArgs.toArray(String[]::new));
        apiContext = new SpringApplicationBuilder(ApiServiceApplication.class)
                .run(withExtraArg(sharedArgs, "--server.port=0"));
        feedContext = new SpringApplicationBuilder(FeedServiceApplication.class)
                .run(withExtraArg(sharedArgs, "--server.port=0"));

        apiBaseUrl = "http://localhost:" + apiContext.getEnvironment().getProperty("local.server.port");
        feedBaseUrl = "http://localhost:" + feedContext.getEnvironment().getProperty("local.server.port");
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }

    @AfterAll
    void tearDown() {
        if (feedContext != null) {
            feedContext.close();
        }
        if (apiContext != null) {
            apiContext.close();
        }
        if (featureContext != null) {
            featureContext.close();
        }
        if (mediaContext != null) {
            mediaContext.close();
        }
        clearSystemProperties();
        minio.stop();
        kafka.stop();
        redis.stop();
        cassandra.stop();
    }

    @Test
    void uploadFinalizeProcessAndSurfaceInFeed() throws Exception {
        UploadSessionResponse upload = createUpload("creator-a", "clip-a.mp4");
        uploadObject(upload.uploadUrl(), "video/mp4", "fake-video-a".getBytes());
        VideoResponse finalized = finalizeVideo("creator-a", upload.uploadSessionId(), "clip-a", 120);

        VideoResponse ready = awaitVideoStatus(finalized.videoId(), VideoStatus.READY);
        assertThat(ready.playbackInfo()).isNotNull();
        assertThat(ready.playbackInfo().manifestUrl()).startsWith("https://cdn.local/dtok-media/processed/");

        Awaitility.await()
                .atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> {
                    FeedResponse feed = forYouFeed("viewer-a");
                    assertThat(feed.items()).extracting("videoId").contains(ready.videoId());
                });
    }

    @Test
    void rejectsLongVideosAndKeepsThemOutOfFeed() throws Exception {
        UploadSessionResponse upload = createUpload("creator-b", "too-long.mp4");
        uploadObject(upload.uploadUrl(), "video/mp4", "fake-video-b".getBytes());
        VideoResponse finalized = finalizeVideo("creator-b", upload.uploadSessionId(), "too-long", 240);

        VideoResponse rejected = awaitVideoStatus(finalized.videoId(), VideoStatus.REJECTED);
        assertThat(rejected.status()).isEqualTo(VideoStatus.REJECTED);

        FeedResponse feed = forYouFeed("viewer-b");
        assertThat(feed.items()).extracting("videoId").doesNotContain(rejected.videoId());
    }

    @Test
    void supportsLikesCommentsAndFollowingFeed() throws Exception {
        UploadSessionResponse upload = createUpload("creator-c", "creator-c.mp4");
        uploadObject(upload.uploadUrl(), "video/mp4", "fake-video-c".getBytes());
        VideoResponse ready = awaitVideoStatus(
                finalizeVideo("creator-c", upload.uploadSessionId(), "creator-c", 90).videoId(),
                VideoStatus.READY
        );

        ActionResponse follow = given()
                .baseUri(apiBaseUrl)
                .header("X-User-Id", "viewer-c")
                .post("/users/{creatorId}/follow", "creator-c")
                .then()
                .statusCode(200)
                .extract()
                .as(ActionResponse.class);
        assertThat(follow.accepted()).isTrue();

        Awaitility.await()
                .atMost(Duration.ofSeconds(20))
                .untilAsserted(() -> {
                    FeedResponse following = given()
                            .baseUri(feedBaseUrl)
                            .header("X-User-Id", "viewer-c")
                            .queryParam("mode", "FOLLOWING")
                            .get("/feed")
                            .then()
                            .statusCode(200)
                            .extract()
                            .as(FeedResponse.class);
                    assertThat(following.items()).extracting("videoId").contains(ready.videoId());
                });

        ActionResponse like = given()
                .baseUri(apiBaseUrl)
                .contentType(ContentType.JSON)
                .header("X-User-Id", "viewer-c")
                .post("/videos/{videoId}/like", ready.videoId())
                .then()
                .statusCode(200)
                .extract()
                .as(ActionResponse.class);
        assertThat(like.accepted()).isTrue();

        CommentResponse comment = given()
                .baseUri(apiBaseUrl)
                .contentType(ContentType.JSON)
                .header("X-User-Id", "viewer-c")
                .body(new CommentRequest("solid clip"))
                .post("/videos/{videoId}/comments", ready.videoId())
                .then()
                .statusCode(200)
                .extract()
                .as(CommentResponse.class);
        assertThat(comment.text()).isEqualTo("solid clip");

        Awaitility.await()
                .atMost(Duration.ofSeconds(20))
                .untilAsserted(() -> {
                    VideoResponse current = fetchVideo(ready.videoId());
                    assertThat(current.likeCount()).isEqualTo(1);
                    assertThat(current.commentCount()).isEqualTo(1);
                });

        CommentsResponse comments = given()
                .baseUri(apiBaseUrl)
                .get("/videos/{videoId}/comments", ready.videoId())
                .then()
                .statusCode(200)
                .extract()
                .as(CommentsResponse.class);
        assertThat(comments.comments()).extracting(CommentResponse::text).contains("solid clip");
    }

    @Test
    void deduplicatesTelemetryBatchesAndUpdatesCounters() throws Exception {
        UploadSessionResponse upload = createUpload("creator-d", "creator-d.mp4");
        uploadObject(upload.uploadUrl(), "video/mp4", "fake-video-d".getBytes());
        VideoResponse ready = awaitVideoStatus(
                finalizeVideo("creator-d", upload.uploadSessionId(), "creator-d", 60).videoId(),
                VideoStatus.READY
        );

        FeedResponse feed = forYouFeed("viewer-d");
        assertThat(feed.items()).extracting("videoId").contains(ready.videoId());

        TelemetryBatchRequest batch = new TelemetryBatchRequest(
                "batch-" + UUID.randomUUID(),
                List.of(
                        new TelemetryEventInput(
                                "evt-" + UUID.randomUUID(),
                                ready.videoId(),
                                TelemetryEventType.PLAY,
                                "session-d",
                                Instant.now(),
                                0,
                                4_000,
                                feed.feedRequestId(),
                                0
                        ),
                        new TelemetryEventInput(
                                "evt-" + UUID.randomUUID(),
                                ready.videoId(),
                                TelemetryEventType.REWATCH,
                                "session-d",
                                Instant.now(),
                                4_000,
                                8_000,
                                feed.feedRequestId(),
                                0
                        )
                )
        );

        TelemetryBatchResponse first = given()
                .baseUri(apiBaseUrl)
                .contentType(ContentType.JSON)
                .header("X-User-Id", "viewer-d")
                .body(batch)
                .post("/telemetry/events")
                .then()
                .statusCode(200)
                .extract()
                .as(TelemetryBatchResponse.class);
        assertThat(first.duplicate()).isFalse();

        TelemetryBatchResponse duplicate = given()
                .baseUri(apiBaseUrl)
                .contentType(ContentType.JSON)
                .header("X-User-Id", "viewer-d")
                .body(batch)
                .post("/telemetry/events")
                .then()
                .statusCode(200)
                .extract()
                .as(TelemetryBatchResponse.class);
        assertThat(duplicate.duplicate()).isTrue();

        Awaitility.await()
                .atMost(Duration.ofSeconds(20))
                .untilAsserted(() -> assertThat(fetchVideo(ready.videoId()).viewCount()).isEqualTo(1));
    }

    private UploadSessionResponse createUpload(String userId, String filename) {
        return given()
                .baseUri(apiBaseUrl)
                .contentType(ContentType.JSON)
                .header("X-User-Id", userId)
                .body(new UploadSessionRequest(filename, "video/mp4"))
                .post("/videos/uploads")
                .then()
                .statusCode(200)
                .extract()
                .as(UploadSessionResponse.class);
    }

    private void uploadObject(String uploadUrl, String contentType, byte[] payload) throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder(URI.create(uploadUrl))
                .header("Content-Type", contentType)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(payload))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isBetween(200, 299);
    }

    private VideoResponse finalizeVideo(String userId, UUID uploadSessionId, String title, int durationSec) {
        return given()
                .baseUri(apiBaseUrl)
                .contentType(ContentType.JSON)
                .header("X-User-Id", userId)
                .body(new FinalizeVideoRequest(uploadSessionId, title, title + "-description", durationSec))
                .post("/videos")
                .then()
                .statusCode(200)
                .extract()
                .as(VideoResponse.class);
    }

    private VideoResponse awaitVideoStatus(UUID videoId, VideoStatus expectedStatus) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(fetchVideo(videoId).status()).isEqualTo(expectedStatus));
        return fetchVideo(videoId);
    }

    private VideoResponse fetchVideo(UUID videoId) {
        return given()
                .baseUri(apiBaseUrl)
                .get("/videos/{videoId}", videoId)
                .then()
                .statusCode(200)
                .extract()
                .as(VideoResponse.class);
    }

    private FeedResponse forYouFeed(String userId) {
        return given()
                .baseUri(feedBaseUrl)
                .header("X-User-Id", userId)
                .queryParam("mode", "FOR_YOU")
                .queryParam("limit", 10)
                .get("/feed")
                .then()
                .statusCode(200)
                .extract()
                .as(FeedResponse.class);
    }

    private void createBucket() throws Exception {
        MinioClient client = MinioClient.builder()
                .endpoint("http://" + minio.getHost() + ":" + minio.getMappedPort(9000))
                .credentials("minio", "minio123")
                .build();
        boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket("dtok-media").build());
        if (!exists) {
            client.makeBucket(MakeBucketArgs.builder().bucket("dtok-media").build());
        }
    }

    private void configureTestcontainersForPodman() throws Exception {
        if (System.getenv("DOCKER_HOST") != null || System.getProperty("docker.host") != null) {
            return;
        }

        Path podmanDir = Path.of(System.getProperty("java.io.tmpdir"), "podman");
        if (!Files.isDirectory(podmanDir)) {
            throw new IllegalStateException("Podman API socket directory not found: " + podmanDir);
        }

        try (Stream<Path> paths = Files.list(podmanDir)) {
            Path socket = paths
                    .filter(path -> path.getFileName().toString().endsWith("-api.sock"))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No Podman API socket found in " + podmanDir));
            System.setProperty("docker.host", "unix://" + socket);
            System.setProperty("org.testcontainers.dockerclient.strategy",
                    "org.testcontainers.dockerclient.UnixSocketClientProviderStrategy");
            System.setProperty("testcontainers.ryuk.disabled", "true");
        }
    }

    private String[] withExtraArg(List<String> sharedArgs, String arg) {
        List<String> args = new ArrayList<>(sharedArgs);
        args.add(arg);
        return args.toArray(String[]::new);
    }

    private void applySystemProperty(String arg) {
        String[] parts = arg.substring(2).split("=", 2);
        System.setProperty(parts[0], parts[1]);
    }

    private void clearSystemProperties() {
        List.of(
                "app.cassandra.host",
                "app.cassandra.port",
                "app.cassandra.datacenter",
                "app.cassandra.keyspace",
                "spring.data.redis.host",
                "spring.data.redis.port",
                "spring.kafka.bootstrap-servers",
                "app.media.endpoint",
                "app.media.access-key",
                "app.media.secret-key",
                "app.media.bucket",
                "app.media.public-base-url",
                "app.media.cdn-base-url",
                "server.port"
        ).forEach(System::clearProperty);
    }
}
