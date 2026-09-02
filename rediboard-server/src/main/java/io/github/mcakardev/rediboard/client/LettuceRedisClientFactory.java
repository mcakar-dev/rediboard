package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.lettuce.core.RedisClient;
import org.springframework.stereotype.Component;

@Component
public class LettuceRedisClientFactory implements RedisClientFactory {

    @Override
    public LettuceConnection connect(RedisInstanceProperties.Instance instance) {
        RedisClient client = RedisClient.create(RedisUriFactory.build(instance));
        return new LettuceConnection(client, client.connect());
    }
}
