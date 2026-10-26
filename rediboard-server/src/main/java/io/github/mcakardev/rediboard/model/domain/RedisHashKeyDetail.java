package io.github.mcakardev.rediboard.model.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record RedisHashKeyDetail(
        String key,
        String type,
        long ttl,
        long fieldCount,
        long memoryUsageBytes,
        String cursor,
        boolean hasMore,
        Map<String, String> value) implements RedisKeyDetail {

    public RedisHashKeyDetail {
        value = value == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(value));
    }
}
