package io.github.mcakardev.rediboard.model.domain;

import org.apache.commons.lang3.StringUtils;

public record KeyDetailQuery(
        String key,
        boolean force,
        String cursor,
        int count,
        String pattern) {

    public static final String DEFAULT_PATTERN = KeyScanQuery.DEFAULT_PATTERN;
    public static final String INITIAL_CURSOR = KeyScanQuery.INITIAL_CURSOR;
    public static final int DEFAULT_COUNT = KeyScanQuery.DEFAULT_COUNT;
    public static final int MIN_COUNT = KeyScanQuery.MIN_COUNT;
    public static final int MAX_COUNT = KeyScanQuery.MAX_COUNT;

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String INVALID_CURSOR_TEMPLATE =
            "SCAN cursor must be a non-negative integer, got: %s";
    private static final String INVALID_COUNT_TEMPLATE =
            "SCAN count must be between %d and %d, got: %d";

    public KeyDetailQuery {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        cursor = StringUtils.isBlank(cursor) ? INITIAL_CURSOR : cursor.trim();
        if (!StringUtils.isNumeric(cursor)) {
            throw new IllegalArgumentException(INVALID_CURSOR_TEMPLATE.formatted(cursor));
        }
        if (count < MIN_COUNT || count > MAX_COUNT) {
            throw new IllegalArgumentException(INVALID_COUNT_TEMPLATE.formatted(MIN_COUNT, MAX_COUNT, count));
        }
        pattern = StringUtils.isBlank(pattern) ? DEFAULT_PATTERN : pattern.trim();
    }

    public static KeyDetailQuery forString(String key, boolean force) {
        return new KeyDetailQuery(key, force, INITIAL_CURSOR, DEFAULT_COUNT, DEFAULT_PATTERN);
    }

    public static KeyDetailQuery of(String key, boolean force, String cursor, int count, String pattern) {
        return new KeyDetailQuery(key, force, cursor, count, pattern);
    }
}
