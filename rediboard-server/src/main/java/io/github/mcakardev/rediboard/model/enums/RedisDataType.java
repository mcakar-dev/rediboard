package io.github.mcakardev.rediboard.model.enums;

import java.util.Locale;
import org.apache.commons.lang3.StringUtils;

public enum RedisDataType {
    STRING("string", true),
    HASH("hash", true),
    LIST("list", true),
    SET("set", true),
    ZSET("zset", true),
    STREAM("stream", true),
    NONE("none", false),
    UNKNOWN("unknown", false);

    private static final String UNSUPPORTED_FILTER_TYPE_TEMPLATE =
            "Unsupported Redis data type filter: %s";

    private final String value;
    private final boolean filterable;

    RedisDataType(String value, boolean filterable) {
        this.value = value;
        this.filterable = filterable;
    }

    public String value() {
        return value;
    }

    public boolean isFilterable() {
        return filterable;
    }

    public static RedisDataType fromRedisType(String rawType) {
        if (StringUtils.isBlank(rawType)) {
            return UNKNOWN;
        }
        String normalized = rawType.trim().toLowerCase(Locale.ROOT);
        for (RedisDataType dataType : values()) {
            if (dataType.value.equals(normalized)) {
                return dataType;
            }
        }
        return UNKNOWN;
    }

    public static RedisDataType parseFilterType(String filterType) {
        if (StringUtils.isBlank(filterType)) {
            return null;
        }
        RedisDataType resolved = fromRedisType(filterType);
        if (!resolved.isFilterable()) {
            throw new IllegalArgumentException(UNSUPPORTED_FILTER_TYPE_TEMPLATE.formatted(filterType.trim()));
        }
        return resolved;
    }
}
