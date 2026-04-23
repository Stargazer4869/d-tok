package com.dtok.contracts.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record FinalizeVideoRequest(
        @NotNull
        UUID uploadSessionId,
        @NotBlank
        @Size(max = 120)
        String title,
        @Size(max = 2_000)
        String description,
        @Min(1)
        @Max(600)
        int durationSec
) {
}
