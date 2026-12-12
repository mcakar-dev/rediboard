package io.github.mcakardev.rediboard.service.support;

import io.github.mcakardev.rediboard.model.domain.RedisInstanceInfo;
import io.github.mcakardev.rediboard.model.domain.RedisKeyspaceStats;
import io.github.mcakardev.rediboard.model.domain.RedisMetricsSnapshot;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import java.time.Instant;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class RedisInfoParserTest {

    private static final String INSTANCE_ID = "localhost-6379-0";
    private static final Instant SAMPLE_TIMESTAMP = Instant.parse("2026-11-04T19:00:00Z");
    private static final String SAMPLE_RAW_INFO = """
            # Server
            redis_version:7.2.4
            redis_mode:standalone
            os:Linux 6.1.0-18-amd64 x86_64
            uptime_in_seconds:86400

            # Clients
            connected_clients:42

            # Memory
            used_memory:13107200
            used_memory_human:12.50M
            used_memory_peak:16777216
            maxmemory:268435456
            maxmemory_human:256.00M
            maxmemory_policy:allkeys-lru

            # Stats
            instantaneous_ops_per_sec:1523
            keyspace_hits:9500
            keyspace_misses:500

            # Keyspace
            db0:keys=12500,expires=2800,avg_ttl=3600
            db1:keys=2734,expires=400,avg_ttl=7200
            db_invalid:keys=abc,expires=-5,malformed
            not_a_db_key:value
            """;

    private final RedisInfoParser parser = new RedisInfoParser();

    @Test
    void givenCompleteRawInfo_whenParseInstanceInfoAndMetricsSnapshot_thenExtractsAllMetricsAndKeyspace() {
        RedisInstanceInfo actualInfo = parser.parseInstanceInfo(INSTANCE_ID, SAMPLE_RAW_INFO, SAMPLE_TIMESTAMP);

        Map<String, RedisKeyspaceStats> expectedKeyspace = Map.of(
                "db0", new RedisKeyspaceStats(12500L, 2800L, 3600L),
                "db1", new RedisKeyspaceStats(2734L, 400L, 7200L));

        Assertions.assertThat(actualInfo.instanceId()).isEqualTo(INSTANCE_ID);
        Assertions.assertThat(actualInfo.timestamp()).isEqualTo(SAMPLE_TIMESTAMP);
        Assertions.assertThat(actualInfo.version()).isEqualTo("7.2.4");
        Assertions.assertThat(actualInfo.mode()).isEqualTo("standalone");
        Assertions.assertThat(actualInfo.os()).isEqualTo("Linux 6.1.0-18-amd64 x86_64");
        Assertions.assertThat(actualInfo.uptimeSeconds()).isEqualTo(86400L);
        Assertions.assertThat(actualInfo.connectedClients()).isEqualTo(42L);
        Assertions.assertThat(actualInfo.usedMemory()).isEqualTo(13107200L);
        Assertions.assertThat(actualInfo.usedMemoryHuman()).isEqualTo("12.50M");
        Assertions.assertThat(actualInfo.usedMemoryPeak()).isEqualTo(16777216L);
        Assertions.assertThat(actualInfo.maxMemory()).isEqualTo(268435456L);
        Assertions.assertThat(actualInfo.maxMemoryHuman()).isEqualTo("256.00M");
        Assertions.assertThat(actualInfo.maxMemoryPolicy()).isEqualTo("allkeys-lru");
        Assertions.assertThat(actualInfo.opsPerSec()).isEqualTo(1523L);
        Assertions.assertThat(actualInfo.keyspaceHits()).isEqualTo(9500L);
        Assertions.assertThat(actualInfo.keyspaceMisses()).isEqualTo(500L);
        Assertions.assertThat(actualInfo.hitRate()).isEqualTo(0.95);
        Assertions.assertThat(actualInfo.totalKeys()).isEqualTo(15234L);
        Assertions.assertThat(actualInfo.keyspace()).usingRecursiveComparison().isEqualTo(expectedKeyspace);
        Assertions.assertThat(actualInfo.sections()).containsKeys("server", "clients", "memory", "stats", "keyspace");

        RedisMetricsSnapshot actualSnapshot = parser.parseMetricsSnapshot(SAMPLE_RAW_INFO, SAMPLE_TIMESTAMP);
        RedisMetricsSnapshot expectedSnapshot = RedisMetricsSnapshot.builder()
                .timestamp(SAMPLE_TIMESTAMP)
                .uptimeSeconds(86400L)
                .connectedClients(42L)
                .usedMemory(13107200L)
                .usedMemoryHuman("12.50M")
                .opsPerSec(1523L)
                .hitRate(0.95)
                .totalKeys(15234L)
                .keyspace(expectedKeyspace)
                .build();

        Assertions.assertThat(actualSnapshot).usingRecursiveComparison().isEqualTo(expectedSnapshot);
    }

    @Test
    void givenEmptyOrMalformedRawInfo_whenParse_thenAppliesSafeZeroAndDefaultFallbacks() {
        String malformedInfo = """
                orphan_key:orphan_val
                #
                # Stats
                invalid_line_without_colon
                :empty_key
                keyspace_hits:not_a_number
                keyspace_misses:0
                # Keyspace
                db2:keys=10,expires=bad,avg_ttl=20,extra=ignored,=missingKey
                """;

        RedisInstanceInfo actual = parser.parseInstanceInfo(INSTANCE_ID, malformedInfo, SAMPLE_TIMESTAMP);
        Assertions.assertThat(actual.hitRate()).isEqualTo(0.0);
        Assertions.assertThat(actual.totalKeys()).isEqualTo(10L);
        Assertions.assertThat(actual.keyspace().get("db2"))
                .usingRecursiveComparison()
                .isEqualTo(new RedisKeyspaceStats(10L, 0L, 20L));
        Assertions.assertThat(actual.sections()).containsKey("default");

        RedisInstanceInfo emptyInfo = parser.parseInstanceInfo(INSTANCE_ID, StringUtils.EMPTY, SAMPLE_TIMESTAMP);
        Assertions.assertThat(emptyInfo.totalKeys()).isZero();
        Assertions.assertThat(emptyInfo.hitRate()).isZero();
        Assertions.assertThat(emptyInfo.sections()).isEmpty();
    }

    @Test
    void givenServerInfoAndModes_whenParseFieldsAndMode_thenExtractsExpectedValues() {
        Map<String, String> fields = parser.parseFields("redis_version:7.2.4\nredis_mode:cluster\n");

        Assertions.assertThat(fields).containsEntry(RedisInfoParser.REDIS_VERSION_KEY, "7.2.4");
        Assertions.assertThat(parser.parseFields(StringUtils.EMPTY)).isEmpty();
        Assertions.assertThat(parser.parseRedisMode(null)).isEqualTo(RedisMode.STANDALONE);
        Assertions.assertThat(parser.parseRedisMode("cluster")).isEqualTo(RedisMode.CLUSTER);
        Assertions.assertThat(parser.parseRedisMode("Sentinel")).isEqualTo(RedisMode.SENTINEL);
        Assertions.assertThat(parser.parseRedisMode("standalone")).isEqualTo(RedisMode.STANDALONE);
        Assertions.assertThat(parser.parseRedisMode("other")).isEqualTo(RedisMode.STANDALONE);
    }
}
