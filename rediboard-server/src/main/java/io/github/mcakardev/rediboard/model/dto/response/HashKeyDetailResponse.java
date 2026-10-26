package io.github.mcakardev.rediboard.model.dto.response;

import java.util.Map;

public record HashKeyDetailResponse(
        String key,
        String type,
        long ttl,
        long fieldCount,
        long memoryUsageBytes,
        String cursor,
        boolean hasMore,
        Map<String, String> value) implements KeyDetailResponse {
}
