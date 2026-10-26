package io.github.mcakardev.rediboard.model.dto.response;

import io.github.mcakardev.rediboard.model.enums.BulkOperationType;

public record BulkKeyOperationResponse(
        BulkOperationType operation,
        int requestedCount,
        long affectedCount) {
}
