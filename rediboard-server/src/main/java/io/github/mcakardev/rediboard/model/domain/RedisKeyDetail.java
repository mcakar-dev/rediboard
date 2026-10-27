package io.github.mcakardev.rediboard.model.domain;

public sealed interface RedisKeyDetail
        permits RedisStringKeyDetail,
                RedisHashKeyDetail,
                RedisSetKeyDetail,
                RedisListKeyDetail,
                RedisZSetKeyDetail,
                RedisStreamKeyDetail {

    String key();

    String type();

    long ttl();

    long memoryUsageBytes();
}
