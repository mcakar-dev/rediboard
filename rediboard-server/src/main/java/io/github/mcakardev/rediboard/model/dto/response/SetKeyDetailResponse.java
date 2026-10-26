package io.github.mcakardev.rediboard.model.dto.response;

import java.util.List;

public record SetKeyDetailResponse(
        String key,
        String type,
        long ttl,
        long size,
        long memoryUsageBytes,
        String cursor,
        boolean hasMore,
        List<String> value) implements KeyDetailResponse {
}
