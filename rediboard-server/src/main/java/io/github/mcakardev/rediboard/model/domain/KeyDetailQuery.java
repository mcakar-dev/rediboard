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
    public static final long MAX_OFFSET = Long.MAX_VALUE - MAX_COUNT;
    public static final String DEFAULT_STREAM_START = "-";
    public static final String DEFAULT_STREAM_END = "+";
    public static final int MAX_KEY_LENGTH = 1024;
    public static final int MAX_PATTERN_LENGTH = KeyScanQuery.MAX_PATTERN_LENGTH;
    public static final int MAX_STREAM_ID_LENGTH = 128;

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String INVALID_LENGTH_TEMPLATE =
            "Key detail %s length must not exceed %d characters";
    private static final String FIELD_KEY = "key";
    private static final String FIELD_PATTERN = "pattern";
    private static final String FIELD_START = "start";
    private static final String FIELD_END = "end";
    private static final String INVALID_CURSOR_TEMPLATE =
            "SCAN cursor must be a non-negative integer, got: %s";
    private static final String INVALID_COUNT_TEMPLATE =
            "SCAN count must be between %d and %d, got: %d";
    private static final String INVALID_OFFSET_TEMPLATE =
            "List offset must be between %d and %d, got: %d";
    private static final String INVALID_LIMIT_TEMPLATE =
            "List limit must be between %d and %d, got: %d";

    public KeyDetailQuery {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        if (key.length() > MAX_KEY_LENGTH) {
            throw new IllegalArgumentException(INVALID_LENGTH_TEMPLATE.formatted(FIELD_KEY, MAX_KEY_LENGTH));
        }
        cursor = StringUtils.isBlank(cursor) ? INITIAL_CURSOR : cursor.trim();
        if (!KeyScanQuery.isValidUnsignedCursor(cursor)) {
            throw new IllegalArgumentException(INVALID_CURSOR_TEMPLATE.formatted(cursor));
        }
        if (count < MIN_COUNT || count > MAX_COUNT) {
            throw new IllegalArgumentException(INVALID_COUNT_TEMPLATE.formatted(MIN_COUNT, MAX_COUNT, count));
        }
        if (offset < DEFAULT_OFFSET || offset > MAX_OFFSET) {
            throw new IllegalArgumentException(
                    INVALID_OFFSET_TEMPLATE.formatted(DEFAULT_OFFSET, MAX_OFFSET, offset));
        }
        if (limit < MIN_COUNT || limit > MAX_COUNT) {
            throw new IllegalArgumentException(INVALID_LIMIT_TEMPLATE.formatted(MIN_COUNT, MAX_COUNT, limit));
        }
        pattern = StringUtils.isBlank(pattern) ? DEFAULT_PATTERN : pattern.trim();
        start = StringUtils.isBlank(start) ? DEFAULT_STREAM_START : start.trim();
        end = StringUtils.isBlank(end) ? DEFAULT_STREAM_END : end.trim();
        if (pattern.length() > MAX_PATTERN_LENGTH) {
            throw new IllegalArgumentException(INVALID_LENGTH_TEMPLATE.formatted(FIELD_PATTERN, MAX_PATTERN_LENGTH));
        }
        if (start.length() > MAX_STREAM_ID_LENGTH) {
            throw new IllegalArgumentException(INVALID_LENGTH_TEMPLATE.formatted(FIELD_START, MAX_STREAM_ID_LENGTH));
        }
        if (end.length() > MAX_STREAM_ID_LENGTH) {
            throw new IllegalArgumentException(INVALID_LENGTH_TEMPLATE.formatted(FIELD_END, MAX_STREAM_ID_LENGTH));
        }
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
