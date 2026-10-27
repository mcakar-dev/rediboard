package io.github.mcakardev.rediboard.model.domain;

import java.util.List;

public record RedisListKeyDetail(
        String key,
        String type,
        long ttl,
        long length,
        long memoryUsageBytes,
        long offset,
        int limit,
        boolean hasMore,
        List<String> value) implements RedisKeyDetail {

    public RedisListKeyDetail {
        value = value == null ? List.of() : List.copyOf(value);
    }
}
