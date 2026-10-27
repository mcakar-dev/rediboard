package io.github.mcakardev.rediboard.model.domain;

import java.util.List;

public record RedisStreamKeyDetail(
        String key,
        String type,
        long ttl,
        long length,
        long memoryUsageBytes,
        String start,
        String end,
        String nextId,
        boolean hasMore,
        List<StreamEntry> value)
        implements RedisKeyDetail {

    public RedisStreamKeyDetail {
        value = value == null ? List.of() : List.copyOf(value);
    }
}
