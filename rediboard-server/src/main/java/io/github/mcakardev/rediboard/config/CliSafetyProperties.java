package io.github.mcakardev.rediboard.config;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "rediboard.cli")
public record CliSafetyProperties(
        boolean allowlistEnabled,
        Set<String> allowedCommands) {

    public static final Set<String> DEFAULT_ALLOWED_COMMANDS = Set.of(
            "PING", "ECHO", "DBSIZE", "TIME", "INFO", "SCAN", "TYPE", "TTL", "PTTL",
            "EXISTS", "GET", "MGET", "STRLEN", "GETRANGE", "HGET", "HMGET", "HGETALL",
            "HKEYS", "HVALS", "HLEN", "HEXISTS", "HSCAN", "LLEN", "LRANGE", "LINDEX",
            "LPOS", "SCARD", "SMEMBERS", "SISMEMBER", "SMISMEMBER", "SRANDMEMBER", "SSCAN",
            "ZCARD", "ZRANGE", "ZREVRANGE", "ZRANGEBYSCORE", "ZSCORE", "ZRANK", "ZREVRANK",
            "ZCOUNT", "ZSCAN", "XLEN", "XRANGE", "XREVRANGE", "XINFO", "MEMORY");

    public CliSafetyProperties {
        allowedCommands = normalizeAllowedCommands(allowedCommands);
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
}
