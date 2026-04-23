package com.dtok.contracts.api;

import java.util.UUID;

public record UploadSessionResponse(
        UUID uploadSessionId,
        String objectKey,
        String uploadUrl
) {
}
