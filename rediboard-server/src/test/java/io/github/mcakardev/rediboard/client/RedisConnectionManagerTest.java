package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisConnectionException;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import org.apache.commons.lang3.StringUtils;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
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

    private static final RedisInstanceProperties.Instance INSTANCE = new RedisInstanceProperties.Instance(
            "Local Redis", "localhost", 6379, null, StringUtils.EMPTY, 0, false, false);

    @Mock
    private RedisClient clientFactoryMockRedisClient;

    @Mock
    private StatefulRedisConnection<String, String> connection;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    @Mock
    private RedisClientFactory clientFactory;

    private RedisConnectionManager connectionManager;

    @BeforeEach
    void setUp() {
        connectionManager = new RedisConnectionManager(clientFactory);
    }

    @Test
    void givenNoCachedConnection_whenGetConnection_thenFactoryCreatesAndCachesIt() {
        Mockito.doReturn(new LettuceConnection(clientFactoryMockRedisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();

        StepVerifier.create(connectionManager.getConnection(INSTANCE))
                .expectNext(reactiveCommands)
                .verifyComplete();
        StepVerifier.create(connectionManager.getConnection(INSTANCE))
                .expectNext(reactiveCommands)
                .verifyComplete();

        Mockito.verify(clientFactory).connect(Mockito.any(RedisInstanceProperties.Instance.class));
    }

    @Test
    void givenReachableInstance_whenCheckStatus_thenReturnsConnected() {
        Mockito.doReturn(new LettuceConnection(clientFactoryMockRedisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(Mono.just("PONG")).when(reactiveCommands).ping();

        StepVerifier.create(connectionManager.checkStatus(INSTANCE))
                .expectNext(ConnectionStatus.CONNECTED)
                .verifyComplete();
    }

    @Test
    void givenCachedStatus_whenCheckStatusCalledAgainWithinTtl_thenReturnsCachedStatusWithoutPingingAgain() {
        Mockito.doReturn(new LettuceConnection(clientFactoryMockRedisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(Mono.just("PONG")).when(reactiveCommands).ping();

        StepVerifier.create(connectionManager.checkStatus(INSTANCE))
                .expectNext(ConnectionStatus.CONNECTED)
                .verifyComplete();
        StepVerifier.create(connectionManager.checkStatus(INSTANCE))
                .expectNext(ConnectionStatus.CONNECTED)
                .verifyComplete();

        Mockito.verify(reactiveCommands).ping();
    }

    @Test
    void givenUnreachableInstance_whenCheckStatus_thenReturnsError() {
        Mockito.doReturn(new LettuceConnection(clientFactoryMockRedisClient, connection))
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
    void givenTimingOutInstance_whenCheckStatus_thenReturnsDisconnected() {
        Mockito.doReturn(new LettuceConnection(clientFactoryMockRedisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(Mono.never()).when(reactiveCommands).ping();

        StepVerifier.withVirtualTime(() -> connectionManager.checkStatus(INSTANCE))
                .thenAwait(RedisConnectionManager.STATUS_CHECK_TIMEOUT)
                .expectNext(ConnectionStatus.DISCONNECTED)
                .verifyComplete();
    }

    @Test
    void givenSilentPeerDuringConnect_whenCheckStatus_thenReturnsDisconnectedWithinTimeout() {
        CountDownLatch releaseConnect = new CountDownLatch(1);
        Mockito.doAnswer(invocation -> {
                    releaseConnect.await(5, TimeUnit.SECONDS);
                    return null;
                })
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));

        try {
            StepVerifier.create(connectionManager.checkStatus(INSTANCE))
                    .expectNext(ConnectionStatus.DISCONNECTED)
                    .expectComplete()
                    .verify(Duration.ofSeconds(5));
        } finally {
            releaseConnect.countDown();
        }
    }

    @Test
    void givenConnectionFailure_whenCheckStatus_thenReturnsDisconnected() {
        Mockito.doThrow(new RedisConnectionException("Connection refused"))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));

        StepVerifier.create(connectionManager.checkStatus(INSTANCE))
                .expectNext(ConnectionStatus.DISCONNECTED)
                .verifyComplete();
    }

    @Test
    void givenFailedConnection_whenShutdown_thenNoNewConnectionAttemptTriggered() {
        Mockito.doThrow(new RedisConnectionException("Failed"))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));

        connectionManager.checkStatus(INSTANCE).block();
        connectionManager.shutdown();

        Mockito.verify(clientFactory).connect(Mockito.any(RedisInstanceProperties.Instance.class));
    }

    @Test
    void givenConnectionThatFailsToClose_whenShutdown_thenFailureIsSwallowed() {
        Mockito.doReturn(new LettuceConnection(clientFactoryMockRedisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doThrow(new IllegalStateException("close failed")).when(connection).close();
        connectionManager.getConnection(INSTANCE).block();

        Assertions.assertThatCode(() -> connectionManager.shutdown()).doesNotThrowAnyException();
    }

    @Test
    void givenCachedConnections_whenShutdown_thenAllConnectionsAndClientsClosed() {
        Mockito.doReturn(new LettuceConnection(clientFactoryMockRedisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        connectionManager.getConnection(INSTANCE).block();

        connectionManager.shutdown();

        Mockito.verify(connection).close();
        Mockito.verify(clientFactoryMockRedisClient).shutdown();
    }

    @Test
    void givenExistingActiveConnection_whenSecondConnectionRegisteredForSameKey_thenPreviousConnectionClosed() {
        RedisClient secondClient = Mockito.mock(RedisClient.class);
        @SuppressWarnings("unchecked")
        StatefulRedisConnection<String, String> secondConnection = Mockito.mock(StatefulRedisConnection.class);
        LettuceConnection firstLettuceConnection = new LettuceConnection(clientFactoryMockRedisClient, connection);
        LettuceConnection secondLettuceConnection = new LettuceConnection(secondClient, secondConnection);

        connectionManager.registerConnection(INSTANCE, firstLettuceConnection);
        connectionManager.registerConnection(INSTANCE, secondLettuceConnection);

        Mockito.verify(connection).close();
        Mockito.verify(clientFactoryMockRedisClient).shutdown();
        Mockito.verify(secondConnection, Mockito.never()).close();
        Mockito.verify(secondClient, Mockito.never()).shutdown();
    }

    @Test
    void givenConnectionCompletingAfterShutdown_whenRegistered_thenItIsClosedImmediately() {
        Mockito.doReturn(new LettuceConnection(clientFactoryMockRedisClient, connection))
                .when(clientFactory)
                .connect(Mockito.any(RedisInstanceProperties.Instance.class));
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        connectionManager.shutdown();

        connectionManager.getConnection(INSTANCE).block();

        Mockito.verify(connection).close();
        Mockito.verify(clientFactoryMockRedisClient).shutdown();
    }

    @Test
    void givenTwoInstancesWithSameNameButDifferentHosts_whenGetConnection_thenSeparateConnectionsCreated() {
        RedisInstanceProperties.Instance first = new RedisInstanceProperties.Instance(
                "Redis", "host-a", 6379, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties.Instance second = new RedisInstanceProperties.Instance(
                "Redis", "host-b", 6379, null, StringUtils.EMPTY, 0, false, false);
        Mockito.doReturn(new LettuceConnection(clientFactoryMockRedisClient, connection))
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

        Mockito.verify(clientFactory).connect(Mockito.any(RedisInstanceProperties.Instance.class));
    }

    @Test
    void givenAnySignal_whenDurationSelectorsInvokedDirectly_thenReturnConfiguredTtls() {
        Assertions.assertThat(RedisConnectionManager.successTtl(
                        new LettuceConnection(clientFactoryMockRedisClient, connection)))
                .isEqualTo(RedisConnectionManager.SUCCESS_CACHE_TTL);
        Assertions.assertThat(RedisConnectionManager.errorTtl(new IllegalStateException("boom")))
                .isEqualTo(RedisConnectionManager.FAILURE_RETRY_COOLDOWN);
        Assertions.assertThat(RedisConnectionManager.emptyTtl()).isEqualTo(Duration.ZERO);
    }
}
