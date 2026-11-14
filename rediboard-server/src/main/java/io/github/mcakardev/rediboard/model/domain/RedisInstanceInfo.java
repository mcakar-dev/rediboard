package io.github.mcakardev.rediboard.model.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import lombok.Builder;
import org.apache.commons.lang3.StringUtils;

@Builder
public record RedisInstanceInfo(
        String instanceId,
        Instant timestamp,
        String version,
        String mode,
        String os,
        long uptimeSeconds,
        long connectedClients,
        long usedMemory,
        String usedMemoryHuman,
        long usedMemoryPeak,
        long maxMemory,
        String maxMemoryHuman,
        String maxMemoryPolicy,
        long opsPerSec,
        long keyspaceHits,
        long keyspaceMisses,
        double hitRate,
        long totalKeys,
        Map<String, RedisKeyspaceStats> keyspace,
        Map<String, Map<String, String>> sections) {

    private static final String INSTANCE_ID_BLANK_MESSAGE = "instanceId must not be blank";
    private static final String TIMESTAMP_NULL_MESSAGE = "timestamp must not be null";
    private static final String UNKNOWN_VALUE = "unknown";
    private static final String ZERO_BYTES_HUMAN = "0B";
    private static final String NOEVICTION_POLICY = "noeviction";

    public RedisInstanceInfo {
        if (StringUtils.isBlank(instanceId)) {
            throw new IllegalArgumentException(INSTANCE_ID_BLANK_MESSAGE);
        }
        Objects.requireNonNull(timestamp, TIMESTAMP_NULL_MESSAGE);
        version = StringUtils.isBlank(version) ? UNKNOWN_VALUE : version;
        mode = StringUtils.isBlank(mode) ? UNKNOWN_VALUE : mode;
        os = StringUtils.isBlank(os) ? UNKNOWN_VALUE : os;
        usedMemoryHuman = StringUtils.isBlank(usedMemoryHuman) ? ZERO_BYTES_HUMAN : usedMemoryHuman;
        maxMemoryHuman = StringUtils.isBlank(maxMemoryHuman) ? ZERO_BYTES_HUMAN : maxMemoryHuman;
        maxMemoryPolicy = StringUtils.isBlank(maxMemoryPolicy) ? NOEVICTION_POLICY : maxMemoryPolicy;
        keyspace = copyKeyspace(keyspace);
        sections = copySections(sections);
    }

    private static Map<String, RedisKeyspaceStats> copyKeyspace(Map<String, RedisKeyspaceStats> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }

    private static Map<String, Map<String, String>> copySections(Map<String, Map<String, String>> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        Map<String, Map<String, String>> copy = new LinkedHashMap<>();
        source.forEach((sectionName, fields) ->
                copy.put(sectionName, fields == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(fields))));
        return Collections.unmodifiableMap(copy);
    }
}
