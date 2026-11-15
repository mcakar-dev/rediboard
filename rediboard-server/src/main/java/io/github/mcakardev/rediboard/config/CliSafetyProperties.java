package io.github.mcakardev.rediboard.config;

import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "rediboard.cli")
public record CliSafetyProperties(
        boolean allowlistEnabled,
        Set<String> allowedCommands,
        int maxConcurrent,
        int maxRequestsPerWindow,
        Duration rateWindow) {

    public static final int DEFAULT_MAX_CONCURRENT = 2;
    public static final int DEFAULT_MAX_REQUESTS_PER_WINDOW = 30;
    public static final Duration DEFAULT_RATE_WINDOW = Duration.ofSeconds(10);

    public static final Set<String> DEFAULT_ALLOWED_COMMANDS = Set.of(
            "PING", "ECHO", "DBSIZE", "TIME", "INFO", "SCAN", "TYPE", "TTL", "PTTL",
            "EXISTS", "GET", "MGET", "STRLEN", "GETRANGE", "HGET", "HMGET", "HGETALL",
            "HKEYS", "HVALS", "HLEN", "HEXISTS", "HSCAN", "LLEN", "LRANGE", "LINDEX",
            "LPOS", "SCARD", "SMEMBERS", "SISMEMBER", "SMISMEMBER", "SRANDMEMBER", "SSCAN",
            "ZCARD", "ZRANGE", "ZREVRANGE", "ZRANGEBYSCORE", "ZSCORE", "ZRANK", "ZREVRANK",
            "ZCOUNT", "ZSCAN", "XLEN", "XRANGE", "XREVRANGE", "XINFO", "MEMORY");

    @ConstructorBinding
    public CliSafetyProperties {
        allowedCommands = normalizeAllowedCommands(allowedCommands);
        maxConcurrent = normalizePositive(maxConcurrent, DEFAULT_MAX_CONCURRENT);
        maxRequestsPerWindow = normalizePositive(maxRequestsPerWindow, DEFAULT_MAX_REQUESTS_PER_WINDOW);
        rateWindow = normalizePositiveDuration(rateWindow, DEFAULT_RATE_WINDOW);
    }

    public CliSafetyProperties(boolean allowlistEnabled, Set<String> allowedCommands) {
        this(
                allowlistEnabled,
                allowedCommands,
                DEFAULT_MAX_CONCURRENT,
                DEFAULT_MAX_REQUESTS_PER_WINDOW,
                DEFAULT_RATE_WINDOW);
    }

    private static Set<String> normalizeAllowedCommands(Set<String> rawCommands) {
        if (rawCommands == null || rawCommands.isEmpty()) {
            return DEFAULT_ALLOWED_COMMANDS;
        }
        Set<String> sanitized = rawCommands.stream()
                .filter(StringUtils::isNotBlank)
                .map(cmd -> cmd.trim().toUpperCase(Locale.ROOT))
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
