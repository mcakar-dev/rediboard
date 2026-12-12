package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class LettuceReactiveRedisInstanceClientTest {

    private static final String INFO_SERVER_SECTION = "server";
    private static final String CONFIG_DATABASES_KEY = "databases";
    private static final int DEFAULT_DATABASES = 16;
    private static final String SERVER_INFO_724 = "redis_version:7.2.4\nredis_mode:standalone\n";
    private static final String SERVER_INFO_701 = "redis_version:7.0.1\n";
    private static final String PING_REPLY = "PONG";
    private static final ConnectionTarget SAMPLE_TARGET =
            new ConnectionTarget("Local Redis", "localhost", 6379, null, StringUtils.EMPTY, 0, false);

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    @Test
    void givenNullTarget_whenCheckStatusOrProbeConnection_thenThrowsNullPointerException() {
        LettuceReactiveRedisInstanceClient client = new LettuceReactiveRedisInstanceClient(connectionManager);

        Assertions.assertThatThrownBy(() -> client.checkStatus(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("target must not be null");
        Assertions.assertThatThrownBy(() -> client.probeConnection(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("target must not be null");
        Mockito.verifyNoInteractions(connectionManager);
    }

    @Test
    void givenTarget_whenCheckStatus_thenDelegatesToConnectionManager() {
        LettuceReactiveRedisInstanceClient client = new LettuceReactiveRedisInstanceClient(connectionManager);
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.eq(SAMPLE_TARGET));

        StepVerifier.create(client.checkStatus(SAMPLE_TARGET))
                .expectNext(ConnectionStatus.CONNECTED)
                .verifyComplete();
    }

    @Test
    void givenReachableRedis_whenProbeConnection_thenReturnsLatencyServerInfoAndDatabases() {
        LettuceReactiveRedisInstanceClient client = new LettuceReactiveRedisInstanceClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.eq(SAMPLE_TARGET));
        Mockito.doReturn(Mono.just(PING_REPLY)).when(reactiveCommands).ping();
        Mockito.doReturn(Mono.just(SERVER_INFO_724))
                .when(reactiveCommands)
                .info(Mockito.eq(INFO_SERVER_SECTION));
        Mockito.doReturn(Mono.just(Map.of(CONFIG_DATABASES_KEY, "32")))
                .when(reactiveCommands)
                .configGet(Mockito.eq(CONFIG_DATABASES_KEY));

        StepVerifier.create(client.probeConnection(SAMPLE_TARGET))
                .assertNext(probe -> {
                    Assertions.assertThat(probe.latencyMs()).isGreaterThanOrEqualTo(0L);
                    Assertions.assertThat(probe.serverInfo()).contains("redis_version:7.2.4");
                    Assertions.assertThat(probe.databases()).isEqualTo(32);
                })
                .verifyComplete();
    }

    @Test
    void givenRestrictedConfigGet_whenProbeConnection_thenFallsBackToDefaultDatabases() {
        LettuceReactiveRedisInstanceClient client = new LettuceReactiveRedisInstanceClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.eq(SAMPLE_TARGET));
        Mockito.doReturn(Mono.just(PING_REPLY)).when(reactiveCommands).ping();
        Mockito.doReturn(Mono.just(SERVER_INFO_701))
                .when(reactiveCommands)
                .info(Mockito.eq(INFO_SERVER_SECTION));
        Mockito.doReturn(Mono.error(new RedisCommandExecutionException("ERR unknown command 'CONFIG'")))
                .when(reactiveCommands)
                .configGet(Mockito.eq(CONFIG_DATABASES_KEY));

        StepVerifier.create(client.probeConnection(SAMPLE_TARGET))
                .assertNext(probe -> {
                    Assertions.assertThat(probe.serverInfo()).isEqualTo(SERVER_INFO_701);
                    Assertions.assertThat(probe.databases()).isEqualTo(DEFAULT_DATABASES);
                })
                .verifyComplete();
    }

    @Test
    void givenUnexpectedRuntimeExceptionOnConfigGet_whenProbeConnection_thenPropagatesError() {
        LettuceReactiveRedisInstanceClient client = new LettuceReactiveRedisInstanceClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.eq(SAMPLE_TARGET));
        Mockito.doReturn(Mono.just(PING_REPLY)).when(reactiveCommands).ping();
        Mockito.doReturn(Mono.just(SERVER_INFO_701))
                .when(reactiveCommands)
                .info(Mockito.eq(INFO_SERVER_SECTION));
        Mockito.doReturn(Mono.error(new IllegalStateException("Connection transport closed")))
                .when(reactiveCommands)
                .configGet(Mockito.eq(CONFIG_DATABASES_KEY));

        StepVerifier.create(client.probeConnection(SAMPLE_TARGET))
                .expectErrorMessage("Connection transport closed")
                .verify();
    }

    @Test
    void givenBlankEmptyZeroNegativeAndInvalidDatabasesConfig_whenProbeConnection_thenFallsBackToDefaultDatabases() {
        LettuceReactiveRedisInstanceClient client = new LettuceReactiveRedisInstanceClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.eq(SAMPLE_TARGET));
        Mockito.doReturn(Mono.just(PING_REPLY)).when(reactiveCommands).ping();
        Mockito.doReturn(Mono.empty()).when(reactiveCommands).info(Mockito.eq(INFO_SERVER_SECTION));
        Mockito.doReturn(Mono.just(Map.of(CONFIG_DATABASES_KEY, "invalid")))
                .when(reactiveCommands)
                .configGet(Mockito.eq(CONFIG_DATABASES_KEY));

        StepVerifier.create(client.probeConnection(SAMPLE_TARGET))
                .assertNext(probe -> {
                    Assertions.assertThat(probe.serverInfo()).isEmpty();
                    Assertions.assertThat(probe.databases()).isEqualTo(DEFAULT_DATABASES);
                })
                .verifyComplete();

        Mockito.doReturn(Mono.just(Map.of()))
                .when(reactiveCommands)
                .configGet(Mockito.eq(CONFIG_DATABASES_KEY));

        StepVerifier.create(client.probeConnection(SAMPLE_TARGET))
                .assertNext(probe -> Assertions.assertThat(probe.databases()).isEqualTo(DEFAULT_DATABASES))
                .verifyComplete();

        Mockito.doReturn(Mono.empty())
                .when(reactiveCommands)
                .configGet(Mockito.eq(CONFIG_DATABASES_KEY));

        StepVerifier.create(client.probeConnection(SAMPLE_TARGET))
                .assertNext(probe -> Assertions.assertThat(probe.databases()).isEqualTo(DEFAULT_DATABASES))
                .verifyComplete();

        Mockito.doReturn(Mono.just(Map.of(CONFIG_DATABASES_KEY, "0")))
                .when(reactiveCommands)
                .configGet(Mockito.eq(CONFIG_DATABASES_KEY));

        StepVerifier.create(client.probeConnection(SAMPLE_TARGET))
                .assertNext(probe -> Assertions.assertThat(probe.databases()).isEqualTo(DEFAULT_DATABASES))
                .verifyComplete();

        Mockito.doReturn(Mono.just(Map.of(CONFIG_DATABASES_KEY, "-4")))
                .when(reactiveCommands)
                .configGet(Mockito.eq(CONFIG_DATABASES_KEY));

        StepVerifier.create(client.probeConnection(SAMPLE_TARGET))
                .assertNext(probe -> Assertions.assertThat(probe.databases()).isEqualTo(DEFAULT_DATABASES))
                .verifyComplete();
    }
}
