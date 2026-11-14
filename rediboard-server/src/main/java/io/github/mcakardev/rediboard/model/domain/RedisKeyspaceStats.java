package io.github.mcakardev.rediboard.model.domain;

import java.util.Objects;

public record RedisKeyspaceStats(long keys, long expires, long avgTtl) {

    private static final long MIN_VALUE = 0L;
    private static final String KEYS_NEGATIVE_MESSAGE = "keys must be non-negative";
    private static final String EXPIRES_NEGATIVE_MESSAGE = "expires must be non-negative";
    private static final String AVG_TTL_NEGATIVE_MESSAGE = "avgTtl must be non-negative";

    public RedisKeyspaceStats {
        if (keys < MIN_VALUE) {
            throw new IllegalArgumentException(KEYS_NEGATIVE_MESSAGE);
        }
        if (expires < MIN_VALUE) {
            throw new IllegalArgumentException(EXPIRES_NEGATIVE_MESSAGE);
        }
        if (avgTtl < MIN_VALUE) {
            throw new IllegalArgumentException(AVG_TTL_NEGATIVE_MESSAGE);
        }
    }

    public static RedisKeyspaceStats of(Long keys, Long expires, Long avgTtl) {
        return new RedisKeyspaceStats(
                Objects.requireNonNullElse(keys, MIN_VALUE),
                Objects.requireNonNullElse(expires, MIN_VALUE),
                Objects.requireNonNullElse(avgTtl, MIN_VALUE));
    }
}
