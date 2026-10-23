package io.github.mcakardev.rediboard.model.domain;

public record RedisKeySummary(
        String key,
        String type,
        long ttl) {}
