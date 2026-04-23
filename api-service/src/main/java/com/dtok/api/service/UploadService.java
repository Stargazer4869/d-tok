package com.dtok.api.service;

import com.dtok.common.domain.UploadSessionRecord;
import com.dtok.common.media.MediaStorageService;
import com.dtok.common.messaging.EventPublisher;
import com.dtok.common.persistence.UploadSessionRepository;
import com.dtok.contracts.Topics;
import com.dtok.contracts.api.UploadSessionRequest;
import com.dtok.contracts.api.UploadSessionResponse;
import com.dtok.contracts.events.VideoUploadInitiatedEvent;
import com.dtok.contracts.model.UploadSessionStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class UploadService {

    private final UploadSessionRepository uploadSessionRepository;
    private final MediaStorageService mediaStorageService;
    private final EventPublisher eventPublisher;

    public UploadService(
            UploadSessionRepository uploadSessionRepository,
            MediaStorageService mediaStorageService,
            EventPublisher eventPublisher
    ) {
        this.uploadSessionRepository = uploadSessionRepository;
        this.mediaStorageService = mediaStorageService;
        this.eventPublisher = eventPublisher;
    }

    public UploadSessionResponse createUploadSession(String creatorId, UploadSessionRequest request) throws Exception {
        UUID uploadSessionId = UUID.randomUUID();
        Instant now = Instant.now();
        String objectKey = "raw/" + creatorId + "/" + uploadSessionId + "/" + sanitizeFilename(request.filename());
        UploadSessionRecord record = new UploadSessionRecord(
                uploadSessionId,
                creatorId,
                objectKey,
                UploadSessionStatus.INITIATED,
                null,
                now
        );
        uploadSessionRepository.save(record);
        eventPublisher.publish(
                Topics.VIDEO_UPLOAD_INITIATED,
                uploadSessionId.toString(),
                new VideoUploadInitiatedEvent(uploadSessionId, creatorId, objectKey, now)
        );
        return new UploadSessionResponse(uploadSessionId, objectKey, mediaStorageService.createUploadUrl(objectKey));
    }

    private String sanitizeFilename(String filename) {
        String sanitized = filename.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "-");
        return sanitized.isBlank() ? "upload.bin" : sanitized;
    }
}
