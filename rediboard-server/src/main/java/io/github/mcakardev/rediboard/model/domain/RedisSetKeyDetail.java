package io.github.mcakardev.rediboard.model.domain;

import java.util.List;

public record RedisSetKeyDetail(
        String key,
        String type,
        long ttl,
        long size,
        long memoryUsageBytes,
        String cursor,
        boolean hasMore,
        List<String> value) implements RedisKeyDetail {

    public RedisSetKeyDetail {
        value = value == null ? List.of() : List.copyOf(value);
    }
}
