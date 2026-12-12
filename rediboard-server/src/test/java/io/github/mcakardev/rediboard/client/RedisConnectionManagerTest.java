package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.lettuce.core.RedisCommandTimeoutException;
import io.lettuce.core.RedisConnectionException;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class RedisConnectionManagerTest {

    private static final ConnectionTarget TARGET =
            new ConnectionTarget("Local Redis", "localhost", 6379, null, StringUtils.EMPTY, 0, false);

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
        Mockito.lenient()
                .doReturn(CompletableFuture.completedFuture(null))
                .when(connection)
                .closeAsync();
    }

    @Test
    void givenNoCachedConnection_whenGetConnection_thenFactoryCreatesAndCachesIt() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();

        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectNext(reactiveCommands)
                .verifyComplete();
        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectNext(reactiveCommands)
                .verifyComplete();

        Mockito.verify(clientFactory).connect(Mockito.any(ConnectionTarget.class));
    }

    @Test
    void givenClosedCachedConnection_whenGetConnection_thenEvictsAndReconnects() {
        @SuppressWarnings("unchecked")
        StatefulRedisConnection<String, String> freshConnection = Mockito.mock(StatefulRedisConnection.class);
        @SuppressWarnings("unchecked")
        RedisReactiveCommands<String, String> freshCommands = Mockito.mock(RedisReactiveCommands.class);

        Mockito.doReturn(new LettuceConnection(connection), new LettuceConnection(freshConnection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true, false).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(freshCommands).when(freshConnection).reactive();

        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectNext(reactiveCommands)
                .verifyComplete();
        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectNext(freshCommands)
                .verifyComplete();

        Mockito.verify(connection).closeAsync();
        Mockito.verify(clientFactory, Mockito.times(2)).connect(Mockito.any(ConnectionTarget.class));
    }

    @Test
    void givenClosedCachedConnectionWithShutdownDuringReconnect_whenGetConnection_thenRejectsAndClosesRefreshedConnection() {
        @SuppressWarnings("unchecked")
        StatefulRedisConnection<String, String> freshConnection = Mockito.mock(StatefulRedisConnection.class);
        Mockito.doReturn(CompletableFuture.completedFuture(null))
                .when(freshConnection)
                .closeAsync();

        Mockito.doReturn(new LettuceConnection(connection))
                .doAnswer(invocation -> {
                    connectionManager.shutdown();
                    return new LettuceConnection(freshConnection);
                })
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true, false).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();

        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectNext(reactiveCommands)
                .verifyComplete();
        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectError(IllegalStateException.class)
                .verify();

        Mockito.verify(connection).closeAsync();
        Mockito.verify(freshConnection, Mockito.atLeastOnce()).closeAsync();
    }

    @Test
    void givenShutdownImmediatelyAfterClosingCachedConnection_whenGetConnection_thenRejectsWithoutReconnecting() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true, false).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doAnswer(invocation -> {
                    connectionManager.shutdown();
                    return CompletableFuture.completedFuture(null);
                })
                .when(connection)
                .closeAsync();

        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectNext(reactiveCommands)
                .verifyComplete();
        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectError(IllegalStateException.class)
                .verify();

        Mockito.verify(clientFactory).connect(Mockito.any(ConnectionTarget.class));
    }

    @Test
    void givenReachableInstance_whenCheckStatus_thenReturnsConnected() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(Mono.just("PONG")).when(reactiveCommands).ping();

        StepVerifier.create(connectionManager.checkStatus(TARGET))
                .expectNext(ConnectionStatus.CONNECTED)
                .verifyComplete();
    }

    @Test
    void givenCachedStatus_whenCheckStatusCalledAgainWithinTtl_thenReturnsCachedStatusWithoutPingingAgain() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(Mono.just("PONG")).when(reactiveCommands).ping();

        StepVerifier.create(connectionManager.checkStatus(TARGET))
                .expectNext(ConnectionStatus.CONNECTED)
                .verifyComplete();
        StepVerifier.create(connectionManager.checkStatus(TARGET))
                .expectNext(ConnectionStatus.CONNECTED)
                .verifyComplete();

        Mockito.verify(reactiveCommands).ping();
    }

    @Test
    void givenUnexpectedRuntimeException_whenCheckStatus_thenReturnsError() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(Mono.error(new IllegalStateException("unexpected failure")))
                .when(reactiveCommands)
                .ping();

        StepVerifier.create(connectionManager.checkStatus(TARGET))
                .expectNext(ConnectionStatus.ERROR)
                .verifyComplete();
    }

    @Test
    void givenRedisCommandTimeoutException_whenCheckStatus_thenReturnsDisconnected() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(Mono.error(new RedisCommandTimeoutException("Command timed out")))
                .when(reactiveCommands)
                .ping();

        StepVerifier.create(connectionManager.checkStatus(TARGET))
                .expectNext(ConnectionStatus.DISCONNECTED)
                .verifyComplete();
    }

    @Test
    void givenTimingOutInstance_whenCheckStatus_thenReturnsDisconnected() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(Mono.never()).when(reactiveCommands).ping();

        StepVerifier.withVirtualTime(() -> connectionManager.checkStatus(TARGET))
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
                .connect(Mockito.any(ConnectionTarget.class));

        try {
            StepVerifier.create(connectionManager.checkStatus(TARGET))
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
                .connect(Mockito.any(ConnectionTarget.class));

        StepVerifier.create(connectionManager.checkStatus(TARGET))
                .expectNext(ConnectionStatus.DISCONNECTED)
                .verifyComplete();
    }

    @Test
    void givenFailedConnection_whenShutdown_thenNoNewConnectionAttemptTriggered() {
        Mockito.doThrow(new RedisConnectionException("Failed"))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));

        connectionManager.checkStatus(TARGET).block();
        connectionManager.shutdown();

        Mockito.verify(clientFactory).connect(Mockito.any(ConnectionTarget.class));
    }

    @Test
    void givenConnectionThatFailsToClose_whenShutdown_thenFailureIsSwallowed() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doThrow(new IllegalStateException("close failed")).when(connection).closeAsync();
        connectionManager.getConnection(TARGET).block();

        Assertions.assertThatCode(() -> connectionManager.shutdown()).doesNotThrowAnyException();

        LettuceConnection wrapper = new LettuceConnection(connection);
        wrapper.close();
        Mockito.verify(connection).close();
    }

    @Test
    void givenConnectionWhoseAsyncCloseCompletesExceptionally_whenShutdown_thenFailureIsLoggedWithoutThrowing() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(CompletableFuture.failedFuture(new IllegalStateException("async close failed")))
                .when(connection)
                .closeAsync();
        connectionManager.getConnection(TARGET).block();

        Assertions.assertThatCode(() -> connectionManager.shutdown()).doesNotThrowAnyException();
    }

    @Test
    void givenCachedConnections_whenShutdown_thenAllConnectionsClosed() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        connectionManager.getConnection(TARGET).block();

        connectionManager.shutdown();

        Mockito.verify(connection).closeAsync();
    }

    @Test
    void givenExistingActiveConnection_whenSecondConnectionRegisteredForSameKey_thenPreviousConnectionClosed() {
        @SuppressWarnings("unchecked")
        StatefulRedisConnection<String, String> secondConnection = Mockito.mock(StatefulRedisConnection.class);
        LettuceConnection firstLettuceConnection = new LettuceConnection(connection);
        LettuceConnection secondLettuceConnection = new LettuceConnection(secondConnection);

        connectionManager.registerConnection(TARGET.connectionPoolKey(), firstLettuceConnection);
        connectionManager.registerConnection(TARGET.connectionPoolKey(), secondLettuceConnection);

        Mockito.verify(connection).closeAsync();
        Mockito.verify(secondConnection, Mockito.never()).closeAsync();
    }

    @Test
    void givenShuttingDownManager_whenGetConnectionOrRegisterConnection_thenRejectsAndClosesImmediately() {
        @SuppressWarnings("unchecked")
        StatefulRedisConnection<String, String> racedConnection = Mockito.mock(StatefulRedisConnection.class);
        Mockito.doReturn(CompletableFuture.completedFuture(null))
                .when(racedConnection)
                .closeAsync();
        Mockito.doAnswer(invocation -> {
                    connectionManager.shutdown();
                    return new LettuceConnection(racedConnection);
                })
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));

        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectError(IllegalStateException.class)
                .verify();

        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectError(IllegalStateException.class)
                .verify();

        Mockito.verify(racedConnection, Mockito.atLeastOnce()).closeAsync();
        Mockito.verify(clientFactory).connect(Mockito.any(ConnectionTarget.class));
    }

    @Test
    void givenTwoTargetsWithSameNameButDifferentHosts_whenGetConnection_thenSeparateConnectionsCreated() {
        ConnectionTarget first =
                new ConnectionTarget("Redis", "host-a", 6379, null, StringUtils.EMPTY, 0, false);
        ConnectionTarget second =
                new ConnectionTarget("Redis", "host-b", 6379, null, StringUtils.EMPTY, 0, false);
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();

        connectionManager.getConnection(first).block();
        connectionManager.getConnection(second).block();

        Mockito.verify(clientFactory, Mockito.times(2)).connect(Mockito.any(ConnectionTarget.class));
    }

    @Test
    void givenTwoTargetsWithDifferentUsersOrSslOnSameHostPort_whenGetConnection_thenSeparateConnectionsCreated() {
        ConnectionTarget alicePlain =
                new ConnectionTarget("Redis", "localhost", 6379, "alice", "secret", 0, false);
        ConnectionTarget bobTls =
                new ConnectionTarget("Redis", "localhost", 6379, "bob", "secret", 0, true);
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();

        connectionManager.getConnection(alicePlain).block();
        connectionManager.getConnection(bobTls).block();

        Mockito.verify(clientFactory, Mockito.times(2)).connect(Mockito.any(ConnectionTarget.class));
    }

    @Test
    void givenConnectFailure_whenGetConnectionCalledTwiceWithinCooldown_thenFactoryInvokedOnlyOnce() {
        Mockito.doThrow(new IllegalStateException("connection refused"))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));

        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectError(IllegalStateException.class)
                .verify();
        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectError(IllegalStateException.class)
                .verify();

        Mockito.verify(clientFactory).connect(Mockito.any(ConnectionTarget.class));
    }

    @Test
    void givenNullConnectionFromFactory_whenGetConnection_thenCompletesEmptyWithoutCachingPermanently() {
        Mockito.doReturn(null, new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();

        StepVerifier.create(connectionManager.getConnection(TARGET)).verifyComplete();
        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectNext(reactiveCommands)
                .verifyComplete();

        Mockito.verify(clientFactory, Mockito.times(2)).connect(Mockito.any(ConnectionTarget.class));
    }

    @Test
    void givenShuttingDownManager_whenCheckStatus_thenReturnsDisconnectedWithoutConnecting() {
        connectionManager.shutdown();

        StepVerifier.create(connectionManager.checkStatus(TARGET))
                .expectNext(ConnectionStatus.DISCONNECTED)
                .verifyComplete();

        Mockito.verifyNoInteractions(clientFactory);
    }

    @Test
    void givenDifferentDatabaseIndicesOnSameInstance_whenGetConnection_thenCreatesIsolatedConnectionsPerDatabase() {
        Mockito.doReturn(new LettuceConnection(connection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();

        StepVerifier.create(connectionManager.getConnection(TARGET, 0))
                .expectNext(reactiveCommands)
                .verifyComplete();
        StepVerifier.create(connectionManager.getConnection(TARGET, 5))
                .expectNext(reactiveCommands)
                .verifyComplete();
        StepVerifier.create(connectionManager.getConnection(TARGET, 5))
                .expectNext(reactiveCommands)
                .verifyComplete();

        ArgumentCaptor<ConnectionTarget> targetCaptor = ArgumentCaptor.forClass(ConnectionTarget.class);
        Mockito.verify(clientFactory, Mockito.times(2)).connect(targetCaptor.capture());
        Assertions.assertThat(targetCaptor.getAllValues())
                .extracting(ConnectionTarget::database)
                .containsExactly(0, 5);
    }

    @Test
    void givenInvalidDatabaseIndex_whenGetConnection_thenEmitsIllegalArgumentExceptionWithoutConnecting() {
        StepVerifier.create(connectionManager.getConnection(TARGET, 16))
                .expectError(IllegalArgumentException.class)
                .verify();

        Mockito.verifyNoInteractions(clientFactory);
    }

    @Test
    void givenSameTarget_whenGetConnectionAndGetCliConnection_thenSeparateConnectionsCreatedAndClosedOnShutdown() {
        @SuppressWarnings("unchecked")
        StatefulRedisConnection<String, String> cliConnection = Mockito.mock(StatefulRedisConnection.class);
        @SuppressWarnings("unchecked")
        RedisReactiveCommands<String, String> cliReactiveCommands = Mockito.mock(RedisReactiveCommands.class);
        Mockito.doReturn(CompletableFuture.completedFuture(null))
                .when(cliConnection)
                .closeAsync();
        Mockito.doReturn(true).when(connection).isOpen();
        Mockito.doReturn(true).when(cliConnection).isOpen();
        Mockito.doReturn(reactiveCommands).when(connection).reactive();
        Mockito.doReturn(cliReactiveCommands).when(cliConnection).reactive();
        Mockito.doReturn(new LettuceConnection(connection), new LettuceConnection(cliConnection))
                .when(clientFactory)
                .connect(Mockito.any(ConnectionTarget.class));

        StepVerifier.create(connectionManager.getConnection(TARGET))
                .expectNext(reactiveCommands)
                .verifyComplete();
        StepVerifier.create(connectionManager.getCliConnection(TARGET))
                .expectNext(cliReactiveCommands)
                .verifyComplete();
        StepVerifier.create(connectionManager.getCliConnection(TARGET))
                .expectNext(cliReactiveCommands)
                .verifyComplete();

        Mockito.verify(clientFactory, Mockito.times(2)).connect(Mockito.any(ConnectionTarget.class));
        connectionManager.shutdown();
        Mockito.verify(connection).closeAsync();
        Mockito.verify(cliConnection).closeAsync();
    }
}
