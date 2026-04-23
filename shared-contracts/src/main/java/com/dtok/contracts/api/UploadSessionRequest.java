package com.dtok.contracts.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UploadSessionRequest(
        @NotBlank
        @Size(max = 255)
        String filename,
        @NotBlank
        @Size(max = 100)
        String contentType
) {
}
