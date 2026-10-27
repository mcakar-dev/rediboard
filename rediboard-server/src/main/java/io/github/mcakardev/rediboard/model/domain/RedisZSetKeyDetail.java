package io.github.mcakardev.rediboard.model.domain;

import java.util.List;

public record RedisZSetKeyDetail(
        String key,
        String type,
        long ttl,
        long size,
        long memoryUsageBytes,
        String cursor,
        boolean hasMore,
        List<ScoredMember> value) implements RedisKeyDetail {

    public RedisZSetKeyDetail {
        value = value == null ? List.of() : List.copyOf(value);
    }
}
