# d-tok

Java/Spring short-form video backend MVP with:
- direct-to-object-storage uploads
- async media processing
- Redis-backed infinite feed
- telemetry ingestion and online feature updates
- eventual consistency for like/comment/view counters

## Modules
- `shared-contracts`: DTOs, enums, and event contracts
- `platform-common`: Cassandra, Redis, MinIO, Kafka, and repository/runtime helpers
- `api-service`: upload, video, interaction, follow, and telemetry APIs
- `feed-service`: low-latency feed reads
- `media-worker`: async upload validation and playback asset publishing
- `feature-worker`: telemetry and interaction aggregation
- `integration-tests`: Podman/Testcontainers end-to-end suite

## Local Runtime
Start local dependencies with:

```bash
podman compose up -d
```

Default endpoints:
- Cassandra: `localhost:9042`
- Redis: `localhost:6379`
- MinIO API: `localhost:9000`
- MinIO console: `localhost:9001`
- Redpanda/Kafka: `localhost:9092`

Run the apps in separate terminals:

```bash
mvn -pl api-service spring-boot:run
mvn -pl feed-service spring-boot:run
mvn -pl media-worker spring-boot:run
mvn -pl feature-worker spring-boot:run
```

Run the full end-to-end suite:

```bash
mvn verify
```

If Testcontainers cannot discover Podman automatically, export:

```bash
export DOCKER_HOST="unix://${TMPDIR}podman/podman-machine-default-api.sock"
export TESTCONTAINERS_RYUK_DISABLED=true
```
