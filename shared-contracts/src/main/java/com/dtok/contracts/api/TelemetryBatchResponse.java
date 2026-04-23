package com.dtok.contracts.api;

public record TelemetryBatchResponse(
        String batchId,
        boolean duplicate,
        int acceptedCount
) {
}
