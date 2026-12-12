package io.github.mcakardev.rediboard.service.support;

import io.github.mcakardev.rediboard.model.domain.RedisInstanceInfo;
import io.github.mcakardev.rediboard.model.domain.RedisKeyspaceStats;
import io.github.mcakardev.rediboard.model.domain.RedisMetricsSnapshot;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import java.time.Instant;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class RedisInfoParser {

    private static final String SECTION_PREFIX = "#";
    private static final String DEFAULT_SECTION_NAME = "default";
    private static final String KEYSPACE_SECTION = "keyspace";
    private static final char FIELD_SEPARATOR = ':';
    private static final String COMMA_SEPARATOR = ",";
    private static final char EQUALS_SEPARATOR = '=';
    private static final Pattern DATABASE_KEY_PATTERN = Pattern.compile("^db\\d+$");

    public static final String REDIS_VERSION_KEY = "redis_version";
    public static final String REDIS_MODE_KEY = "redis_mode";
    private static final String OS_KEY = "os";
    private static final String UPTIME_SECONDS_KEY = "uptime_in_seconds";
    private static final String CONNECTED_CLIENTS_KEY = "connected_clients";
    private static final String USED_MEMORY_KEY = "used_memory";
    private static final String USED_MEMORY_HUMAN_KEY = "used_memory_human";
    private static final String USED_MEMORY_PEAK_KEY = "used_memory_peak";
    private static final String MAX_MEMORY_KEY = "maxmemory";
    private static final String MAX_MEMORY_HUMAN_KEY = "maxmemory_human";
    private static final String MAX_MEMORY_POLICY_KEY = "maxmemory_policy";
    private static final String OPS_PER_SEC_KEY = "instantaneous_ops_per_sec";
    private static final String KEYSPACE_HITS_KEY = "keyspace_hits";
    private static final String KEYSPACE_MISSES_KEY = "keyspace_misses";

    private static final String KEYS_STAT_KEY = "keys";
    private static final String EXPIRES_STAT_KEY = "expires";
    private static final String AVG_TTL_STAT_KEY = "avg_ttl";

    private static final long ZERO_LONG = 0L;
    private static final double ZERO_DOUBLE = 0.0;

    public RedisInstanceInfo parseInstanceInfo(String instanceId, String rawInfo, Instant timestamp) {
        ParsedInfo parsed = parseRawSections(rawInfo);
        Map<String, String> flatFields = parsed.flatFields();
        Map<String, RedisKeyspaceStats> keyspace = parseKeyspaceSection(parsed.sections().get(KEYSPACE_SECTION));
        long hits = parseNonNegativeLong(flatFields.get(KEYSPACE_HITS_KEY));
        long misses = parseNonNegativeLong(flatFields.get(KEYSPACE_MISSES_KEY));

        return RedisInstanceInfo.builder()
                .instanceId(instanceId)
                .timestamp(timestamp)
                .version(flatFields.get(REDIS_VERSION_KEY))
                .mode(flatFields.get(REDIS_MODE_KEY))
                .os(flatFields.get(OS_KEY))
                .uptimeSeconds(parseNonNegativeLong(flatFields.get(UPTIME_SECONDS_KEY)))
                .connectedClients(parseNonNegativeLong(flatFields.get(CONNECTED_CLIENTS_KEY)))
                .usedMemory(parseNonNegativeLong(flatFields.get(USED_MEMORY_KEY)))
                .usedMemoryHuman(flatFields.get(USED_MEMORY_HUMAN_KEY))
                .usedMemoryPeak(parseNonNegativeLong(flatFields.get(USED_MEMORY_PEAK_KEY)))
                .maxMemory(parseNonNegativeLong(flatFields.get(MAX_MEMORY_KEY)))
                .maxMemoryHuman(flatFields.get(MAX_MEMORY_HUMAN_KEY))
                .maxMemoryPolicy(flatFields.get(MAX_MEMORY_POLICY_KEY))
                .opsPerSec(parseNonNegativeLong(flatFields.get(OPS_PER_SEC_KEY)))
                .keyspaceHits(hits)
                .keyspaceMisses(misses)
                .hitRate(calculateHitRate(hits, misses))
                .totalKeys(calculateTotalKeys(keyspace))
                .keyspace(keyspace)
                .sections(parsed.sections())
                .build();
    }

    public RedisMetricsSnapshot parseMetricsSnapshot(String rawInfo, Instant timestamp) {
        ParsedInfo parsed = parseRawSections(rawInfo);
        Map<String, String> flatFields = parsed.flatFields();
        Map<String, RedisKeyspaceStats> keyspace = parseKeyspaceSection(parsed.sections().get(KEYSPACE_SECTION));
        long hits = parseNonNegativeLong(flatFields.get(KEYSPACE_HITS_KEY));
        long misses = parseNonNegativeLong(flatFields.get(KEYSPACE_MISSES_KEY));

        return RedisMetricsSnapshot.builder()
                .timestamp(timestamp)
                .uptimeSeconds(parseNonNegativeLong(flatFields.get(UPTIME_SECONDS_KEY)))
                .connectedClients(parseNonNegativeLong(flatFields.get(CONNECTED_CLIENTS_KEY)))
                .usedMemory(parseNonNegativeLong(flatFields.get(USED_MEMORY_KEY)))
                .usedMemoryHuman(flatFields.get(USED_MEMORY_HUMAN_KEY))
                .opsPerSec(parseNonNegativeLong(flatFields.get(OPS_PER_SEC_KEY)))
                .hitRate(calculateHitRate(hits, misses))
                .totalKeys(calculateTotalKeys(keyspace))
                .keyspace(keyspace)
                .build();
    }

    public Map<String, String> parseFields(String rawInfo) {
        return Collections.unmodifiableMap(parseRawSections(rawInfo).flatFields());
    }

    public RedisMode parseRedisMode(String rawMode) {
        if (StringUtils.isBlank(rawMode)) {
            return RedisMode.STANDALONE;
        }
        String normalized = rawMode.trim().toUpperCase(Locale.ROOT);
        if (RedisMode.CLUSTER.name().equals(normalized)) {
            return RedisMode.CLUSTER;
        }
        if (RedisMode.SENTINEL.name().equals(normalized)) {
            return RedisMode.SENTINEL;
        }
        return RedisMode.STANDALONE;
    }

    private static ParsedInfo parseRawSections(String rawInfo) {
        if (StringUtils.isBlank(rawInfo)) {
            return new ParsedInfo(Map.of(), Map.of());
        }
        Map<String, Map<String, String>> sections = new LinkedHashMap<>();
        Map<String, String> flatFields = new LinkedHashMap<>();
        String currentSection = DEFAULT_SECTION_NAME;
        Iterator<String> lineIterator = rawInfo.lines().iterator();

        while (lineIterator.hasNext()) {
            String line = lineIterator.next().trim();
            if (line.startsWith(SECTION_PREFIX)) {
                currentSection = extractSectionName(line, currentSection);
            } else {
                appendFieldIfValid(line, currentSection, sections, flatFields);
            }
        }
        return new ParsedInfo(sections, flatFields);
    }

    private static String extractSectionName(String headerLine, String fallbackSection) {
        String name = headerLine.substring(SECTION_PREFIX.length()).trim().toLowerCase(Locale.ROOT);
        return StringUtils.isBlank(name) ? fallbackSection : name;
    }

    private static void appendFieldIfValid(
            String line,
            String sectionName,
            Map<String, Map<String, String>> sections,
            Map<String, String> flatFields) {
        int separatorIndex = line.indexOf(FIELD_SEPARATOR);
        if (separatorIndex <= 0) {
            return;
        }
        String key = line.substring(0, separatorIndex).trim();
        String value = line.substring(separatorIndex + 1).trim();
        sections.computeIfAbsent(sectionName, ignored -> new LinkedHashMap<>()).put(key, value);
        flatFields.put(key, value);
    }

    private static Map<String, RedisKeyspaceStats> parseKeyspaceSection(Map<String, String> keyspaceFields) {
        if (keyspaceFields == null) {
            return Map.of();
        }
        Map<String, RedisKeyspaceStats> result = new LinkedHashMap<>();
        keyspaceFields.forEach((dbName, rawStats) -> {
            if (DATABASE_KEY_PATTERN.matcher(dbName).matches()) {
                result.put(dbName, parseDatabaseStats(rawStats));
            }
        });
        return Collections.unmodifiableMap(result);
    }

    private static RedisKeyspaceStats parseDatabaseStats(String rawStats) {
        long keys = ZERO_LONG;
        long expires = ZERO_LONG;
        long avgTtl = ZERO_LONG;
        for (String token : rawStats.split(COMMA_SEPARATOR)) {
            int eqIndex = token.indexOf(EQUALS_SEPARATOR);
            if (eqIndex > 0) {
                String statName = token.substring(0, eqIndex).trim();
                long statValue = parseNonNegativeLong(token.substring(eqIndex + 1).trim());
                if (KEYS_STAT_KEY.equals(statName)) {
                    keys = statValue;
                } else if (EXPIRES_STAT_KEY.equals(statName)) {
                    expires = statValue;
                } else if (AVG_TTL_STAT_KEY.equals(statName)) {
                    avgTtl = statValue;
                }
            }
        }
        return new RedisKeyspaceStats(keys, expires, avgTtl);
    }

    private static long parseNonNegativeLong(String rawValue) {
        if (StringUtils.isBlank(rawValue)) {
            return ZERO_LONG;
        }
        try {
            long parsed = Long.parseLong(rawValue.trim());
            return Math.max(ZERO_LONG, parsed);
        } catch (NumberFormatException ex) {
            log.debug("Failed to parse numeric INFO field '{}', defaulting to 0: {}", rawValue, ex.getMessage());
            return ZERO_LONG;
        }
    }

    private static double calculateHitRate(long hits, long misses) {
        long totalLookups = hits + misses;
        if (totalLookups <= ZERO_LONG) {
            return ZERO_DOUBLE;
        }
        return (double) hits / totalLookups;
    }

    private static long calculateTotalKeys(Map<String, RedisKeyspaceStats> keyspace) {
        return keyspace.values().stream().mapToLong(RedisKeyspaceStats::keys).sum();
    }

    private record ParsedInfo(
            Map<String, Map<String, String>> sections,
            Map<String, String> flatFields) {
    }
}
