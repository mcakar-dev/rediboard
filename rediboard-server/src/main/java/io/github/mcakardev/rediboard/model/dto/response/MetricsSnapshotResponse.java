package io.github.mcakardev.rediboard.model.dto.response;

import java.time.Instant;
import java.util.Map;

public record MetricsSnapshotResponse(
        Instant timestamp,
        long uptimeSeconds,
        long connectedClients,
        long usedMemory,
        String usedMemoryHuman,
        long opsPerSec,
        double hitRate,
        long totalKeys,
        Map<String, KeyspaceDatabaseStatsResponse> keyspace) {
}
