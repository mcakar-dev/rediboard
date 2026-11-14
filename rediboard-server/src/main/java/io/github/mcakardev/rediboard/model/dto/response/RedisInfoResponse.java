package io.github.mcakardev.rediboard.model.dto.response;

import java.time.Instant;
import java.util.Map;

public record RedisInfoResponse(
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
        Map<String, KeyspaceDatabaseStatsResponse> keyspace,
        Map<String, Map<String, String>> sections) {
}
