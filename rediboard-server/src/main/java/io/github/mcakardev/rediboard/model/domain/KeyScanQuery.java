package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import org.apache.commons.lang3.StringUtils;

public record KeyScanQuery(
        String pattern,
        String excludePattern,
        RedisDataType type,
        String cursor,
        int count) {

    public static final String DEFAULT_PATTERN = "*";
    public static final String INITIAL_CURSOR = "0";
    public static final int DEFAULT_COUNT = 100;
    public static final int MIN_COUNT = 1;
    public static final int MAX_COUNT = 1000;
    public static final int MAX_PATTERN_LENGTH = 512;

    private static final String INVALID_CURSOR_TEMPLATE =
            "SCAN cursor must be a non-negative integer, got: %s";
    private static final String INVALID_COUNT_TEMPLATE =
            "SCAN count must be between %d and %d, got: %d";
    private static final String INVALID_PATTERN_LENGTH_TEMPLATE =
            "SCAN %s length must not exceed %d characters";
    private static final String FIELD_PATTERN = "pattern";
    private static final String FIELD_EXCLUDE_PATTERN = "excludePattern";
    private static final String UNSUPPORTED_TYPE_TEMPLATE =
            "Unsupported Redis data type filter: %s";

    public KeyScanQuery(String pattern, RedisDataType type, String cursor, int count) {
        this(pattern, null, type, cursor, count);
    }

    public KeyScanQuery {
        pattern = StringUtils.isBlank(pattern) ? DEFAULT_PATTERN : pattern.trim();
        excludePattern = StringUtils.isBlank(excludePattern) ? null : excludePattern.trim();
        cursor = StringUtils.isBlank(cursor) ? INITIAL_CURSOR : cursor.trim();
        if (pattern.length() > MAX_PATTERN_LENGTH) {
            throw new IllegalArgumentException(
                    INVALID_PATTERN_LENGTH_TEMPLATE.formatted(FIELD_PATTERN, MAX_PATTERN_LENGTH));
        }
        if (excludePattern != null && excludePattern.length() > MAX_PATTERN_LENGTH) {
            throw new IllegalArgumentException(
                    INVALID_PATTERN_LENGTH_TEMPLATE.formatted(FIELD_EXCLUDE_PATTERN, MAX_PATTERN_LENGTH));
        }
        if (!isValidUnsignedCursor(cursor)) {
            throw new IllegalArgumentException(INVALID_CURSOR_TEMPLATE.formatted(cursor));
        }
        if (count < MIN_COUNT || count > MAX_COUNT) {
            throw new IllegalArgumentException(INVALID_COUNT_TEMPLATE.formatted(MIN_COUNT, MAX_COUNT, count));
        }
        if (type != null && !type.isFilterable()) {
            throw new IllegalArgumentException(UNSUPPORTED_TYPE_TEMPLATE.formatted(type.value()));
        }
    }

    public static boolean isValidUnsignedCursor(String cursor) {
        if (StringUtils.isEmpty(cursor)) {
            return false;
        }
        for (int index = 0; index < cursor.length(); index++) {
            char ch = cursor.charAt(index);
            if (ch < '0' || ch > '9') {
                return false;
            }
        }
        try {
            Long.parseUnsignedLong(cursor);
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    public static KeyScanQuery of(String pattern, String rawType, String cursor, int count) {
        return of(pattern, null, rawType, cursor, count);
    }

    public static KeyScanQuery of(
            String pattern, String excludePattern, String rawType, String cursor, int count) {
        return new KeyScanQuery(
                pattern, excludePattern, RedisDataType.parseFilterType(rawType), cursor, count);
    }
}
