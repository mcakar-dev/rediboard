package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.RedisInstanceInfo;
import io.github.mcakardev.rediboard.model.domain.RedisKeyspaceStats;
import io.github.mcakardev.rediboard.model.domain.RedisMetricsSnapshot;
import io.github.mcakardev.rediboard.model.dto.response.KeyspaceDatabaseStatsResponse;
import io.github.mcakardev.rediboard.model.dto.response.MetricsSnapshotResponse;
import io.github.mcakardev.rediboard.model.dto.response.RedisInfoResponse;
import java.time.Instant;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class MonitoringMapperTest {

    private static final String INSTANCE_ID = "localhost-6379-0";
    private static final Instant SAMPLE_TIMESTAMP = Instant.parse("2026-11-04T19:00:00Z");
    private static final String REDIS_VERSION = "7.2.4";
    private static final String REDIS_MODE = "standalone";
    private static final String OS_NAME = "Linux";
    private static final long UPTIME_SECONDS = 3600L;
    private static final long CONNECTED_CLIENTS = 8L;
    private static final long USED_MEMORY = 1048576L;
    private static final String USED_MEMORY_HUMAN = "1.00M";
    private static final long USED_MEMORY_PEAK = 2097152L;
    private static final long MAX_MEMORY = 67108864L;
    private static final String MAX_MEMORY_HUMAN = "64.00M";
    private static final String MAX_MEMORY_POLICY = "volatile-lru";
    private static final long OPS_PER_SEC = 120L;
    private static final long HITS = 90L;
    private static final long MISSES = 10L;
    private static final double HIT_RATE = 0.9;
    private static final long KEYS_COUNT = 500L;
    private static final long EXPIRES_COUNT = 100L;
    private static final long AVG_TTL = 12000L;
    private static final String DB_ZERO = "db0";

    private final MonitoringMapper mapper = Mappers.getMapper(MonitoringMapper.class);

    @Test
    void givenDomainModels_whenMapToDtoResponses_thenMapsAllFieldsAndHandlesNulls() {
        RedisInstanceInfo domainInfo = RedisInstanceInfo.builder()
                .instanceId(INSTANCE_ID)
                .timestamp(SAMPLE_TIMESTAMP)
                .version(REDIS_VERSION)
                .mode(REDIS_MODE)
                .os(OS_NAME)
                .uptimeSeconds(UPTIME_SECONDS)
                .connectedClients(CONNECTED_CLIENTS)
                .usedMemory(USED_MEMORY)
                .usedMemoryHuman(USED_MEMORY_HUMAN)
                .usedMemoryPeak(USED_MEMORY_PEAK)
                .maxMemory(MAX_MEMORY)
                .maxMemoryHuman(MAX_MEMORY_HUMAN)
                .maxMemoryPolicy(MAX_MEMORY_POLICY)
                .opsPerSec(OPS_PER_SEC)
                .keyspaceHits(HITS)
                .keyspaceMisses(MISSES)
                .hitRate(HIT_RATE)
                .totalKeys(KEYS_COUNT)
                .keyspace(Map.of(DB_ZERO, new RedisKeyspaceStats(KEYS_COUNT, EXPIRES_COUNT, AVG_TTL)))
                .sections(Map.of("server", Map.of("redis_version", REDIS_VERSION)))
                .build();

        RedisInfoResponse expectedInfoResponse = new RedisInfoResponse(
                INSTANCE_ID,
                SAMPLE_TIMESTAMP,
                REDIS_VERSION,
                REDIS_MODE,
                OS_NAME,
                UPTIME_SECONDS,
                CONNECTED_CLIENTS,
                USED_MEMORY,
                USED_MEMORY_HUMAN,
                USED_MEMORY_PEAK,
                MAX_MEMORY,
                MAX_MEMORY_HUMAN,
                MAX_MEMORY_POLICY,
                OPS_PER_SEC,
                HITS,
                MISSES,
                HIT_RATE,
                KEYS_COUNT,
                Map.of(DB_ZERO, new KeyspaceDatabaseStatsResponse(KEYS_COUNT, EXPIRES_COUNT, AVG_TTL)),
                Map.of("server", Map.of("redis_version", REDIS_VERSION)));

        RedisInfoResponse actualInfoResponse = mapper.toInfoResponse(domainInfo);
        Assertions.assertThat(actualInfoResponse)
                .usingRecursiveComparison()
                .isEqualTo(expectedInfoResponse);

        RedisMetricsSnapshot domainSnapshot = RedisMetricsSnapshot.builder()
                .timestamp(SAMPLE_TIMESTAMP)
                .uptimeSeconds(UPTIME_SECONDS)
                .connectedClients(CONNECTED_CLIENTS)
                .usedMemory(USED_MEMORY)
                .usedMemoryHuman(USED_MEMORY_HUMAN)
                .opsPerSec(OPS_PER_SEC)
                .hitRate(HIT_RATE)
                .totalKeys(KEYS_COUNT)
                .keyspace(Map.of(DB_ZERO, new RedisKeyspaceStats(KEYS_COUNT, EXPIRES_COUNT, AVG_TTL)))
                .build();

        MetricsSnapshotResponse expectedSnapshotResponse = new MetricsSnapshotResponse(
                SAMPLE_TIMESTAMP,
                UPTIME_SECONDS,
                CONNECTED_CLIENTS,
                USED_MEMORY,
                USED_MEMORY_HUMAN,
                OPS_PER_SEC,
                HIT_RATE,
                KEYS_COUNT,
                Map.of(DB_ZERO, new KeyspaceDatabaseStatsResponse(KEYS_COUNT, EXPIRES_COUNT, AVG_TTL)));

        MetricsSnapshotResponse actualSnapshotResponse = mapper.toMetricsSnapshotResponse(domainSnapshot);
        Assertions.assertThat(actualSnapshotResponse)
                .usingRecursiveComparison()
                .isEqualTo(expectedSnapshotResponse);

        Assertions.assertThat(mapper.toInfoResponse(null)).isNull();
        Assertions.assertThat(mapper.toMetricsSnapshotResponse(null)).isNull();
        Assertions.assertThat(mapper.toKeyspaceDatabaseStatsResponse(null)).isNull();
        Assertions.assertThat(mapper.toKeyspaceResponseMap(null)).isNull();
    }
}
