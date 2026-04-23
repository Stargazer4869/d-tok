package com.dtok.contracts.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record TelemetryBatchRequest(
        @NotBlank
        String batchId,
        @Valid
        @NotEmpty
        List<TelemetryEventInput> events
) {
}
