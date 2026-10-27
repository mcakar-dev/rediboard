package io.github.mcakardev.rediboard.model.dto.response;

import java.util.List;

public record ZSetKeyDetailResponse(
        String key,
        String type,
        long ttl,
        long size,
        long memoryUsageBytes,
        String cursor,
        boolean hasMore,
        List<ScoredMemberResponse> value) implements KeyDetailResponse {

    public ZSetKeyDetailResponse {
        value = value == null ? List.of() : List.copyOf(value);
    }
}
