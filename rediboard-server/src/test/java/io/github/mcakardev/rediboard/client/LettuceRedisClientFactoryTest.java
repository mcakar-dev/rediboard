package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisConfig;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import io.lettuce.core.resource.ClientResources;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import reactor.core.publisher.Mono;

@Testcontainers
class LettuceRedisClientFactoryTest {

    private final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    private ClientResources clientResources;
    private RedisClient redisClient;
    private LettuceConnection connection;

    @BeforeEach
    void setUp() {
        RedisConfig config = new RedisConfig();
        clientResources = config.clientResources();
        redisClient = config.redisClient(clientResources);
    }

    @AfterEach
    void tearDown() {
        if (connection != null) {
            connection.close();
        }
        redisClient.shutdown();
        clientResources.shutdown();
        redis.stop();
    }

    @Test
    void givenRunningRedis_whenConnect_thenConnectionRespondsToPing() {
        redis.start();
        ConnectionTarget target = new ConnectionTarget(
                "Testcontainers Redis",
                redis.getHost(),
                redis.getMappedPort(6379),
                null,
                StringUtils.EMPTY,
                0,
                false);
        LettuceRedisClientFactory factory = new LettuceRedisClientFactory(redisClient);

        connection = factory.connect(target);
        RedisReactiveCommands<String, String> reactive = connection.connection().reactive();
        String pong = Mono.from(reactive.ping()).block();

        Assertions.assertThat(pong).isEqualTo("PONG");
    }

    @Test
    void givenUnreachableRedis_whenConnect_thenThrowsRedisException() {
        ConnectionTarget target = new ConnectionTarget(
                "Unreachable Redis", "127.0.0.1", 65432, null, StringUtils.EMPTY, 0, false);
        LettuceRedisClientFactory factory = new LettuceRedisClientFactory(redisClient);

        Assertions.assertThatThrownBy(() -> factory.connect(target))
                .isInstanceOf(RuntimeException.class);
    }
}
