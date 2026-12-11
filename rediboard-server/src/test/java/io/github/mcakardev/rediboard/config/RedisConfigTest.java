package io.github.mcakardev.rediboard.config;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.resource.ClientResources;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class RedisConfigTest {

    @Test
    void givenRedisConfig_whenCreatingBeans_thenConfiguresClientResourcesAndSharedRedisClient() {
        RedisConfig config = new RedisConfig();
        ClientResources resources = config.clientResources();
        RedisClient client = config.redisClient(resources);
        try {
            ClientOptions options = client.getOptions();
            Assertions.assertThat(resources).isNotNull();
            Assertions.assertThat(options.getRequestQueueSize()).isEqualTo(RedisConfig.MAX_REQUEST_QUEUE_SIZE);
            Assertions.assertThat(options.getDisconnectedBehavior())
                    .isEqualTo(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS);
            Assertions.assertThat(options.getTimeoutOptions().isTimeoutCommands()).isTrue();
            Assertions.assertThat(options.getSocketOptions().getConnectTimeout())
                    .isEqualTo(RedisConfig.CONNECT_TIMEOUT);
        } finally {
            client.shutdown();
            resources.shutdown();
        }
    }
}
