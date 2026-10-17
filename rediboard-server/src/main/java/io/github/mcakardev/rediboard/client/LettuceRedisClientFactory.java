package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.resource.ClientResources;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class LettuceRedisClientFactory implements RedisClientFactory {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final int MAX_REQUEST_QUEUE_SIZE = 256;

    private final ClientResources clientResources;

    @Override
    public LettuceConnection connect(RedisInstanceProperties.Instance instance) {
        RedisClient client = RedisClient.create(clientResources, RedisUriFactory.build(instance));
        client.setOptions(ClientOptions.builder()
                .requestQueueSize(MAX_REQUEST_QUEUE_SIZE)
                .disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS)
                .socketOptions(SocketOptions.builder()
                        .connectTimeout(CONNECT_TIMEOUT)
                        .build())
                .build());
        try {
            return new LettuceConnection(client, client.connect());
        } catch (RuntimeException ex) {
            log.warn("Failed to connect to Redis instance {}: {}", instance.name(), ex.getMessage());
            client.shutdown();
            throw ex;
        }
    }
}
