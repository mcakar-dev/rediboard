package io.github.mcakardev.rediboard.model.dto.request;

import java.util.List;

public record BulkKeyOperationRequest(
        String operation,
        List<String> keys,
        Long ttl) {
}
