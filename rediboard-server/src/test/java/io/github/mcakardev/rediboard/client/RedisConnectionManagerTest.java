package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.time.Duration;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class RedisConnectionManagerTest {

    private static final RedisInstanceProperties.Instance INSTANCE =
            new RedisInstanceProperties.Instance("Local Redis", "localhost", 6379, "", 0, false, false);

    @Mock
    private RedisClientFactory clientFactory;

    @Mock
    private RedisClient redisClient;

    @Mock
    private StatefulRedisConnection<String, String> connection;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    private RedisConnectionManager connectionManager;

    @BeforeEach
    void setUp() {
        connectionManager = new RedisConnectionManager(clientFactory);
    }

    @Test
    void givenNoCachedConnection_whenGetConnection_thenFactoryCreatesAndCachesIt() {
        Mockito.doReturn(new LettuceConnection(redisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();

        StepVerifier.create(connectionManager.getConnection(INSTANCE))
                .expectNext(reactiveCommands)
                .verifyComplete();
        StepVerifier.create(connectionManager.getConnection(INSTANCE))
                .expectNext(reactiveCommands)
                .verifyComplete();

        Mockito.verify(clientFactory, Mockito.times(1)).connect(Mockito.any(RedisInstanceProperties.Instance.class));
    }

    @Test
    void givenReachableInstance_whenCheckStatus_thenReturnsConnected() {
        Mockito.doReturn(new LettuceConnection(redisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(Mono.just("PONG")).when(reactiveCommands).ping();

        StepVerifier.create(connectionManager.checkStatus(INSTANCE))
                .expectNext(ConnectionStatus.CONNECTED)
                .verifyComplete();
    }

    @Test
    void givenUnreachableInstance_whenCheckStatus_thenReturnsError() {
        Mockito.doReturn(new LettuceConnection(redisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(Mono.error(new IllegalStateException("connection refused")))
                .when(reactiveCommands)
                .ping();

        StepVerifier.create(connectionManager.checkStatus(INSTANCE))
                .expectNext(ConnectionStatus.ERROR)
                .verifyComplete();
    }

    @Test
    void givenCachedConnections_whenShutdown_thenAllConnectionsAndClientsClosed() {
        Mockito.doReturn(new LettuceConnection(redisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        connectionManager.getConnection(INSTANCE).block();

        connectionManager.shutdown();

        Mockito.verify(connection).close();
        Mockito.verify(redisClient).shutdown();
    }

    @Test
    void givenTwoInstancesWithSameNameButDifferentHosts_whenGetConnection_thenSeparateConnectionsCreated() {
        RedisInstanceProperties.Instance first =
                new RedisInstanceProperties.Instance("Redis", "host-a", 6379, "", 0, false, false);
        RedisInstanceProperties.Instance second =
                new RedisInstanceProperties.Instance("Redis", "host-b", 6379, "", 0, false, false);
        Mockito.doReturn(new LettuceConnection(redisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();

        connectionManager.getConnection(first).block();
        connectionManager.getConnection(second).block();

        Mockito.verify(clientFactory, Mockito.times(2)).connect(Mockito.any(RedisInstanceProperties.Instance.class));
    }

    @Test
    void givenConnectFailure_whenCheckStatusCalledTwiceWithinCooldown_thenFactoryInvokedOnlyOnce() {
        Mockito.doThrow(new IllegalStateException("connection refused"))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));

        StepVerifier.create(connectionManager.checkStatus(INSTANCE))
                .expectNext(ConnectionStatus.ERROR)
                .verifyComplete();
        StepVerifier.create(connectionManager.checkStatus(INSTANCE))
                .expectNext(ConnectionStatus.ERROR)
                .verifyComplete();

        Mockito.verify(clientFactory, Mockito.times(1)).connect(Mockito.any(RedisInstanceProperties.Instance.class));
    }

    @Test
    void givenAnySignal_whenDurationSelectorsInvokedDirectly_thenReturnConfiguredTtls() {
        Assertions.assertThat(RedisConnectionManager.successTtl(new LettuceConnection(redisClient, connection)))
                .isEqualTo(RedisConnectionManager.SUCCESS_CACHE_TTL);
        Assertions.assertThat(RedisConnectionManager.errorTtl(new IllegalStateException("boom")))
                .isEqualTo(RedisConnectionManager.FAILURE_RETRY_COOLDOWN);
        Assertions.assertThat(RedisConnectionManager.emptyTtl()).isEqualTo(Duration.ZERO);
    }
}
