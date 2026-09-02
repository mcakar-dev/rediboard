package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;

public interface RedisClientFactory {

    LettuceConnection connect(RedisInstanceProperties.Instance instance);
}
