package io.github.mcakardev.rediboard.model.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import lombok.Builder;
import org.apache.commons.lang3.StringUtils;

@Builder
public record RedisMetricsSnapshot(
        Instant timestamp,
        long uptimeSeconds,
        long connectedClients,
        long usedMemory,
        String usedMemoryHuman,
        long opsPerSec,
        double hitRate,
        long totalKeys,
        Map<String, RedisKeyspaceStats> keyspace) {

    private static final String TIMESTAMP_NULL_MESSAGE = "timestamp must not be null";
    private static final String ZERO_BYTES_HUMAN = "0B";

    public RedisMetricsSnapshot {
        Objects.requireNonNull(timestamp, TIMESTAMP_NULL_MESSAGE);
        usedMemoryHuman = StringUtils.isBlank(usedMemoryHuman) ? ZERO_BYTES_HUMAN : usedMemoryHuman;
        keyspace = keyspace == null || keyspace.isEmpty()
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(keyspace));
    }
}
