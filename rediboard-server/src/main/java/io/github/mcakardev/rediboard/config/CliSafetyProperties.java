package io.github.mcakardev.rediboard.config;

import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "rediboard.cli")
public record CliSafetyProperties(
        @DefaultValue("true") boolean enabled,
        boolean allowlistEnabled,
        Set<String> allowedCommands,
        int maxConcurrent,
        int maxRequestsPerWindow,
        Duration rateWindow) {

    public static final boolean DEFAULT_ENABLED = true;
    public static final int DEFAULT_MAX_CONCURRENT = 2;
    public static final int DEFAULT_MAX_REQUESTS_PER_WINDOW = 30;
    public static final Duration DEFAULT_RATE_WINDOW = Duration.ofSeconds(10);

    private static final String WHITESPACE_REGEX = "\\s+";
    private static final String SINGLE_SPACE = " ";

    public static final Set<String> DEFAULT_ALLOWED_COMMANDS = Set.of(
            "PING", "ECHO", "DBSIZE", "TIME", "INFO", "SCAN", "TYPE", "TTL", "PTTL",
            "EXISTS", "GET", "MGET", "STRLEN", "GETRANGE", "HGET", "HMGET", "HGETALL",
            "HKEYS", "HVALS", "HLEN", "HEXISTS", "HSCAN", "LLEN", "LRANGE", "LINDEX",
            "LPOS", "SCARD", "SMEMBERS", "SISMEMBER", "SMISMEMBER", "SRANDMEMBER", "SSCAN",
            "ZCARD", "ZRANGE", "ZREVRANGE", "ZRANGEBYSCORE", "ZSCORE", "ZRANK", "ZREVRANK",
            "ZCOUNT", "ZSCAN", "XLEN", "XRANGE", "XREVRANGE",
            "XINFO STREAM", "XINFO GROUPS", "XINFO CONSUMERS", "MEMORY USAGE");

    public CliSafetyProperties {
        allowedCommands = normalizeAllowedCommands(allowedCommands);
        maxConcurrent = normalizePositive(maxConcurrent, DEFAULT_MAX_CONCURRENT);
        maxRequestsPerWindow = normalizePositive(maxRequestsPerWindow, DEFAULT_MAX_REQUESTS_PER_WINDOW);
        rateWindow = normalizePositiveDuration(rateWindow, DEFAULT_RATE_WINDOW);
    }

    private static Set<String> normalizeAllowedCommands(Set<String> rawCommands) {
        if (rawCommands == null || rawCommands.isEmpty()) {
            return DEFAULT_ALLOWED_COMMANDS;
        }
        Set<String> sanitized = rawCommands.stream()
                .filter(StringUtils::isNotBlank)
                .map(cmd -> cmd.trim().replaceAll(WHITESPACE_REGEX, SINGLE_SPACE).toUpperCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        return sanitized.isEmpty() ? DEFAULT_ALLOWED_COMMANDS : sanitized;
    }

    private static int normalizePositive(int value, int fallback) {
        return value > 0 ? value : fallback;
    }

    private static Duration normalizePositiveDuration(Duration duration, Duration fallback) {
        return duration != null && !duration.isZero() && !duration.isNegative() ? duration : fallback;
    }
}
