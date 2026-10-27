package io.github.mcakardev.rediboard.model.domain;

import org.apache.commons.lang3.StringUtils;

public record KeyDetailQuery(
        String key,
        boolean force,
        String cursor,
        int count,
        String pattern,
        long offset,
        int limit,
        String start,
        String end) {

    public static final String DEFAULT_PATTERN = KeyScanQuery.DEFAULT_PATTERN;
    public static final String INITIAL_CURSOR = KeyScanQuery.INITIAL_CURSOR;
    public static final int DEFAULT_COUNT = KeyScanQuery.DEFAULT_COUNT;
    public static final int MIN_COUNT = KeyScanQuery.MIN_COUNT;
    public static final int MAX_COUNT = KeyScanQuery.MAX_COUNT;
    public static final long DEFAULT_OFFSET = 0L;
    public static final String DEFAULT_STREAM_START = "-";
    public static final String DEFAULT_STREAM_END = "+";

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String INVALID_CURSOR_TEMPLATE =
            "SCAN cursor must be a non-negative integer, got: %s";
    private static final String INVALID_COUNT_TEMPLATE =
            "SCAN count must be between %d and %d, got: %d";
    private static final String INVALID_OFFSET_TEMPLATE =
            "List offset must be non-negative, got: %d";
    private static final String INVALID_LIMIT_TEMPLATE =
            "List limit must be between %d and %d, got: %d";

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
        if (offset < DEFAULT_OFFSET) {
            throw new IllegalArgumentException(INVALID_OFFSET_TEMPLATE.formatted(offset));
        }
        if (limit < MIN_COUNT || limit > MAX_COUNT) {
            throw new IllegalArgumentException(INVALID_LIMIT_TEMPLATE.formatted(MIN_COUNT, MAX_COUNT, limit));
        }
        pattern = StringUtils.isBlank(pattern) ? DEFAULT_PATTERN : pattern.trim();
        start = StringUtils.isBlank(start) ? DEFAULT_STREAM_START : start.trim();
        end = StringUtils.isBlank(end) ? DEFAULT_STREAM_END : end.trim();
    }

    public static KeyDetailQuery forString(String key, boolean force) {
        return new KeyDetailQuery(
                key,
                force,
                INITIAL_CURSOR,
                DEFAULT_COUNT,
                DEFAULT_PATTERN,
                DEFAULT_OFFSET,
                DEFAULT_COUNT,
                DEFAULT_STREAM_START,
                DEFAULT_STREAM_END);
    }

    public static KeyDetailQuery of(String key, boolean force, String cursor, int count, String pattern) {
        return new KeyDetailQuery(
                key,
                force,
                cursor,
                count,
                pattern,
                DEFAULT_OFFSET,
                count,
                DEFAULT_STREAM_START,
                DEFAULT_STREAM_END);
    }

    public static KeyDetailQuery of(
            String key, boolean force, String cursor, int count, String pattern, long offset, int limit) {
        return new KeyDetailQuery(
                key,
                force,
                cursor,
                count,
                pattern,
                offset,
                limit,
                DEFAULT_STREAM_START,
                DEFAULT_STREAM_END);
    }

    public static KeyDetailQuery of(
            String key,
            boolean force,
            String cursor,
            int count,
            String pattern,
            long offset,
            int limit,
            String start,
            String end) {
        return new KeyDetailQuery(key, force, cursor, count, pattern, offset, limit, start, end);
    }
}
