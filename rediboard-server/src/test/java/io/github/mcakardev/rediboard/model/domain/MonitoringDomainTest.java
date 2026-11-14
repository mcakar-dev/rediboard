package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.RedisInfoSection;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class MonitoringDomainTest {

    private static final String INSTANCE_ID = "localhost-6379-0";
    private static final Instant SAMPLE_TIMESTAMP = Instant.parse("2026-11-04T19:00:00Z");
    private static final String REDIS_VERSION = "7.2.4";
    private static final String REDIS_MODE = "standalone";
    private static final String OS_NAME = "Linux 6.1";
    private static final String USED_MEMORY_HUMAN = "12.50M";
    private static final String MAX_MEMORY_HUMAN = "256.00M";
    private static final String MAX_MEMORY_POLICY = "allkeys-lru";
    private static final String DB_ZERO = "db0";
    private static final String SERVER_SECTION = "server";
    private static final String VERSION_KEY = "redis_version";
    private static final long NEGATIVE_VALUE = -1L;
    private static final long KEYS_COUNT = 1500L;
    private static final long EXPIRES_COUNT = 250L;
    private static final long AVG_TTL_MS = 3600L;
    private static final long UPTIME_SECONDS = 86400L;
    private static final long CONNECTED_CLIENTS = 12L;
    private static final long USED_MEMORY = 13107200L;
    private static final long USED_MEMORY_PEAK = 16777216L;
    private static final long MAX_MEMORY = 268435456L;
    private static final long OPS_PER_SEC = 450L;
    private static final long KEYSPACE_HITS = 950L;
    private static final long KEYSPACE_MISSES = 50L;
    private static final double HIT_RATE = 0.95;

    @Test
    void givenSectionStrings_whenFromValue_thenResolvesExpectedEnumOrThrows() {
        Assertions.assertThat(RedisInfoSection.fromValue(null)).isEqualTo(RedisInfoSection.ALL);
        Assertions.assertThat(RedisInfoSection.fromValue(StringUtils.EMPTY)).isEqualTo(RedisInfoSection.ALL);
        Assertions.assertThat(RedisInfoSection.fromValue("   ")).isEqualTo(RedisInfoSection.ALL);
        Assertions.assertThat(RedisInfoSection.fromValue("SERVER")).isEqualTo(RedisInfoSection.SERVER);
        Assertions.assertThat(RedisInfoSection.fromValue(" clients ")).isEqualTo(RedisInfoSection.CLIENTS);
        Assertions.assertThat(RedisInfoSection.fromValue("memory")).isEqualTo(RedisInfoSection.MEMORY);
        Assertions.assertThat(RedisInfoSection.fromValue("stats")).isEqualTo(RedisInfoSection.STATS);
        Assertions.assertThat(RedisInfoSection.fromValue("keyspace")).isEqualTo(RedisInfoSection.KEYSPACE);
        Assertions.assertThat(RedisInfoSection.SERVER.getSectionName()).isEqualTo(SERVER_SECTION);

        Assertions.assertThatThrownBy(() -> RedisInfoSection.fromValue("replication"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("replication");
    }

    @Test
    void givenKeyspaceStatsInputs_whenConstructAndFactoryCalled_thenValidatesNonNegativeValues() {
        RedisKeyspaceStats stats = RedisKeyspaceStats.of(KEYS_COUNT, EXPIRES_COUNT, AVG_TTL_MS);
        RedisKeyspaceStats expectedStats = new RedisKeyspaceStats(KEYS_COUNT, EXPIRES_COUNT, AVG_TTL_MS);
        Assertions.assertThat(stats).usingRecursiveComparison().isEqualTo(expectedStats);

        RedisKeyspaceStats defaultStats = RedisKeyspaceStats.of(null, null, null);
        Assertions.assertThat(defaultStats)
                .usingRecursiveComparison()
                .isEqualTo(new RedisKeyspaceStats(0L, 0L, 0L));

        Assertions.assertThatThrownBy(() -> new RedisKeyspaceStats(NEGATIVE_VALUE, 0L, 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("keys");
        Assertions.assertThatThrownBy(() -> new RedisKeyspaceStats(0L, NEGATIVE_VALUE, 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expires");
        Assertions.assertThatThrownBy(() -> new RedisKeyspaceStats(0L, 0L, NEGATIVE_VALUE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("avgTtl");
    }

    @Test
    void givenValidAndFallbackFields_whenBuildRedisInstanceInfo_thenAppliesDefaultsAndImmutableMaps() {
        Map<String, String> innerSection = new HashMap<>();
        innerSection.put(VERSION_KEY, REDIS_VERSION);
        Map<String, Map<String, String>> sections = new HashMap<>();
        sections.put(SERVER_SECTION, innerSection);
        sections.put("emptySection", null);

        RedisInstanceInfo info = RedisInstanceInfo.builder()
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
                .keyspaceHits(KEYSPACE_HITS)
                .keyspaceMisses(KEYSPACE_MISSES)
                .hitRate(HIT_RATE)
                .totalKeys(KEYS_COUNT)
                .keyspace(Map.of(DB_ZERO, new RedisKeyspaceStats(KEYS_COUNT, EXPIRES_COUNT, AVG_TTL_MS)))
                .sections(sections)
                .build();

        Assertions.assertThat(info.instanceId()).isEqualTo(INSTANCE_ID);
        Assertions.assertThat(info.version()).isEqualTo(REDIS_VERSION);
        Assertions.assertThat(info.sections().get("emptySection")).isEmpty();

        RedisInstanceInfo defaultedInfo = RedisInstanceInfo.builder()
                .instanceId(INSTANCE_ID)
                .timestamp(SAMPLE_TIMESTAMP)
                .version(StringUtils.EMPTY)
                .mode(null)
                .os(" ")
                .usedMemoryHuman(null)
                .maxMemoryHuman(StringUtils.EMPTY)
                .maxMemoryPolicy(" ")
                .keyspace(Collections.emptyMap())
                .sections(Collections.emptyMap())
                .build();

        Assertions.assertThat(defaultedInfo.version()).isEqualTo("unknown");
        Assertions.assertThat(defaultedInfo.mode()).isEqualTo("unknown");
        Assertions.assertThat(defaultedInfo.os()).isEqualTo("unknown");
        Assertions.assertThat(defaultedInfo.usedMemoryHuman()).isEqualTo("0B");
        Assertions.assertThat(defaultedInfo.maxMemoryHuman()).isEqualTo("0B");
        Assertions.assertThat(defaultedInfo.maxMemoryPolicy()).isEqualTo("noeviction");
        Assertions.assertThat(defaultedInfo.keyspace()).isEmpty();
        Assertions.assertThat(defaultedInfo.sections()).isEmpty();

        RedisInstanceInfo nullMapsInfo = RedisInstanceInfo.builder()
                .instanceId(INSTANCE_ID)
                .timestamp(SAMPLE_TIMESTAMP)
                .keyspace(null)
                .sections(null)
                .build();
        Assertions.assertThat(nullMapsInfo.keyspace()).isEmpty();
        Assertions.assertThat(nullMapsInfo.sections()).isEmpty();

        Assertions.assertThatThrownBy(() -> RedisInstanceInfo.builder()
                        .instanceId(StringUtils.EMPTY)
                        .timestamp(SAMPLE_TIMESTAMP)
                        .build())
                .isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatThrownBy(() -> RedisInstanceInfo.builder()
                        .instanceId(INSTANCE_ID)
                        .timestamp(null)
                        .build())
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void givenMetricsSnapshotFields_whenBuildRedisMetricsSnapshot_thenAppliesDefaultsAndValidatesTimestamp() {
        RedisMetricsSnapshot snapshot = RedisMetricsSnapshot.builder()
                .timestamp(SAMPLE_TIMESTAMP)
                .uptimeSeconds(UPTIME_SECONDS)
                .connectedClients(CONNECTED_CLIENTS)
                .usedMemory(USED_MEMORY)
                .usedMemoryHuman(USED_MEMORY_HUMAN)
                .opsPerSec(OPS_PER_SEC)
                .hitRate(HIT_RATE)
                .totalKeys(KEYS_COUNT)
                .keyspace(Map.of(DB_ZERO, new RedisKeyspaceStats(KEYS_COUNT, EXPIRES_COUNT, AVG_TTL_MS)))
                .build();

        Assertions.assertThat(snapshot.usedMemoryHuman()).isEqualTo(USED_MEMORY_HUMAN);
        Assertions.assertThat(snapshot.keyspace()).containsKey(DB_ZERO);

        RedisMetricsSnapshot fallbackSnapshot = RedisMetricsSnapshot.builder()
                .timestamp(SAMPLE_TIMESTAMP)
                .usedMemoryHuman(StringUtils.EMPTY)
                .keyspace(null)
                .build();
        Assertions.assertThat(fallbackSnapshot.usedMemoryHuman()).isEqualTo("0B");
        Assertions.assertThat(fallbackSnapshot.keyspace()).isEmpty();

        RedisMetricsSnapshot emptyKeyspaceSnapshot = RedisMetricsSnapshot.builder()
                .timestamp(SAMPLE_TIMESTAMP)
                .usedMemoryHuman(USED_MEMORY_HUMAN)
                .keyspace(Map.of())
                .build();
        Assertions.assertThat(emptyKeyspaceSnapshot.keyspace()).isEmpty();

        Assertions.assertThatThrownBy(() -> RedisMetricsSnapshot.builder().timestamp(null).build())
                .isInstanceOf(NullPointerException.class);
    }
}
