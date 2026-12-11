package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.lettuce.core.RedisClient;
import io.lettuce.core.codec.StringCodec;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class LettuceRedisClientFactory implements RedisClientFactory {

    private final RedisClient redisClient;

    @Override
    public LettuceConnection connect(ConnectionTarget target) {
        try {
            return new LettuceConnection(redisClient.connect(StringCodec.UTF8, RedisUriFactory.build(target)));
        } catch (RuntimeException ex) {
            log.warn("Failed to connect to Redis instance {}: {}", target.name(), ex.getMessage());
            throw ex;
        }
    }
}
