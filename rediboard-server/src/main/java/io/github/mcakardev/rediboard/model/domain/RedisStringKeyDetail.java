package io.github.mcakardev.rediboard.model.domain;

public record RedisStringKeyDetail(
        String key,
        String type,
        long ttl,
        long size,
        long memoryUsageBytes,
        String encoding,
        boolean valueTruncated,
        String value) implements RedisKeyDetail {

    public static final String UTF8_ENCODING = "utf8";
}
