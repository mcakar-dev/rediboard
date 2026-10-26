package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.BulkOperationType;

public record BulkKeyOperationResult(
        BulkOperationType operation,
        int requestedCount,
        long affectedCount) {
}
