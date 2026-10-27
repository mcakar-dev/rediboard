package io.github.mcakardev.rediboard.model.dto.response;

import java.util.List;

public record StreamKeyDetailResponse(
        String key,
        String type,
        long ttl,
        long length,
        long memoryUsageBytes,
        String start,
        String end,
        String nextId,
        boolean hasMore,
        List<StreamEntryResponse> value)
        implements KeyDetailResponse {

    public StreamKeyDetailResponse {
        value = value == null ? List.of() : List.copyOf(value);
    }
}
