package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import reactor.core.publisher.Mono;

@Testcontainers
class LettuceRedisClientFactoryTest {

    private final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    private LettuceConnection connection;

    @AfterEach
    void tearDown() {
        if (connection != null) {
            connection.close();
        }
        redis.stop();
    }

    @Test
    void givenRunningRedis_whenConnect_thenConnectionRespondsToPing() {
        redis.start();
        RedisInstanceProperties.Instance instance = new RedisInstanceProperties.Instance(
                "Testcontainers Redis", redis.getHost(), redis.getMappedPort(6379), "", 0, false, false);
        LettuceRedisClientFactory factory = new LettuceRedisClientFactory();

        connection = factory.connect(instance);
        RedisReactiveCommands<String, String> reactive = connection.connection().reactive();
        String pong = Mono.from(reactive.ping()).block();

        Assertions.assertThat(pong).isEqualTo("PONG");
    }
}
