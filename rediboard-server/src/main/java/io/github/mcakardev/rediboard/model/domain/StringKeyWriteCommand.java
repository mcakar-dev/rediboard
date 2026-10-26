package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import org.apache.commons.lang3.StringUtils;

public record StringKeyWriteCommand(
        String key,
        String value,
        Long ttl) {

    public static final long PERSISTENT_TTL = -1L;

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String VALUE_NULL_MESSAGE = "Key value must not be null";
    private static final String UNSUPPORTED_CREATE_TYPE_TEMPLATE =
            "Only 'string' key creation is supported in this endpoint, got: %s";
    private static final String INVALID_TTL_TEMPLATE =
            "TTL must be a positive number of seconds or -1 (no expiration), got: %d";

    public StringKeyWriteCommand {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        if (value == null) {
            throw new IllegalArgumentException(VALUE_NULL_MESSAGE);
        }
        if (ttl != null && ttl != PERSISTENT_TTL && ttl <= 0L) {
            throw new IllegalArgumentException(INVALID_TTL_TEMPLATE.formatted(ttl));
        }
    }

    public static StringKeyWriteCommand forCreate(String key, String rawType, String value, Long ttl) {
        if (StringUtils.isNotBlank(rawType) && RedisDataType.fromRedisType(rawType) != RedisDataType.STRING) {
            throw new IllegalArgumentException(UNSUPPORTED_CREATE_TYPE_TEMPLATE.formatted(rawType.trim()));
        }
        return new StringKeyWriteCommand(key, value, ttl);
    }
}
