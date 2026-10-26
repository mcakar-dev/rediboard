package io.github.mcakardev.rediboard.model.domain;

public sealed interface RedisKeyDetail
        permits RedisStringKeyDetail, RedisHashKeyDetail, RedisSetKeyDetail {

    String key();

    String type();

    long ttl();

    long memoryUsageBytes();
}
