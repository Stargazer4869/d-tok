package com.dtok.common.media;

import com.dtok.common.config.AppMediaProperties;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.http.Method;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

public class MediaStorageService {

    private final MinioClient minioClient;
    private final AppMediaProperties properties;

    public MediaStorageService(MinioClient minioClient, AppMediaProperties properties) {
        this.minioClient = minioClient;
        this.properties = properties;
    }

    public String createUploadUrl(String objectKey) throws Exception {
        return minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                .method(Method.PUT)
                .bucket(properties.bucket())
                .object(objectKey)
                .expiry(60 * 15)
                .build());
    }

    public boolean objectExists(String objectKey) {
        try {
            minioClient.statObject(StatObjectArgs.builder().bucket(properties.bucket()).object(objectKey).build());
            return true;
        } catch (Exception exception) {
            return false;
        }
    }

    public void putText(String objectKey, String content, String contentType) throws Exception {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        putBytes(objectKey, bytes, contentType);
    }

    public void putBytes(String objectKey, byte[] bytes, String contentType) throws Exception {
        minioClient.putObject(PutObjectArgs.builder()
                .bucket(properties.bucket())
                .object(objectKey)
                .stream(new ByteArrayInputStream(bytes), bytes.length, -1)
                .contentType(contentType)
                .build());
    }

    public String resolvePublicUrl(String objectKey) {
        String baseUrl = properties.cdnBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = properties.publicBaseUrl();
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = properties.endpoint() + "/" + properties.bucket();
        }
        return baseUrl.endsWith("/") ? baseUrl + objectKey : baseUrl + "/" + objectKey;
    }
}
