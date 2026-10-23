package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import org.apache.commons.lang3.StringUtils;

public record KeyScanQuery(
        String pattern,
        RedisDataType type,
        String cursor,
        int count) {

    public static final String DEFAULT_PATTERN = "*";
    public static final String INITIAL_CURSOR = "0";
    public static final int DEFAULT_COUNT = 100;
    public static final int MIN_COUNT = 1;
    public static final int MAX_COUNT = 1000;

    private static final String INVALID_CURSOR_TEMPLATE =
            "SCAN cursor must be a non-negative integer, got: %s";
    private static final String INVALID_COUNT_TEMPLATE =
            "SCAN count must be between %d and %d, got: %d";
    private static final String UNSUPPORTED_TYPE_TEMPLATE =
            "Unsupported Redis data type filter: %s";

    public KeyScanQuery {
        pattern = StringUtils.isBlank(pattern) ? DEFAULT_PATTERN : pattern.trim();
        cursor = StringUtils.isBlank(cursor) ? INITIAL_CURSOR : cursor.trim();
        if (!StringUtils.isNumeric(cursor)) {
            throw new IllegalArgumentException(INVALID_CURSOR_TEMPLATE.formatted(cursor));
        }
        if (count < MIN_COUNT || count > MAX_COUNT) {
            throw new IllegalArgumentException(INVALID_COUNT_TEMPLATE.formatted(MIN_COUNT, MAX_COUNT, count));
        }
        if (type != null && !type.isFilterable()) {
            throw new IllegalArgumentException(UNSUPPORTED_TYPE_TEMPLATE.formatted(type.value()));
        }
    }

    public static KeyScanQuery of(String pattern, String rawType, String cursor, int count) {
        return new KeyScanQuery(pattern, RedisDataType.parseFilterType(rawType), cursor, count);
    }
}
