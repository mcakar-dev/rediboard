package io.github.mcakardev.rediboard.model.dto.response;

import java.util.List;

public record ListKeyDetailResponse(
        String key,
        String type,
        long ttl,
        long length,
        long memoryUsageBytes,
        long offset,
        int limit,
        boolean hasMore,
        List<String> value) implements KeyDetailResponse {

    public ListKeyDetailResponse {
        value = value == null ? List.of() : List.copyOf(value);
    }
}
