package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.RedisConnectionManager;
import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.exception.ReadOnlyInstanceException;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ConnectionTestResult;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.lettuce.core.RedisConnectionException;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;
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
class InstanceServiceImplTest {

    private static final int DEFAULT_PORT = 6379;
    private static final int SECONDARY_PORT = 6380;
    private static final String HOST_A = "host-a";
    private static final String HOST_B = "host-b";
    private static final String LOCALHOST_INSTANCE_ID = "localhost-6379-0";
    private static final String UNKNOWN_INSTANCE_ID = "missing-redis";
    private static final String INFO_SERVER_SECTION = "server";
    private static final String CONFIG_DATABASES_KEY = "databases";

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    @Test
    void givenConfiguredInstances_whenListInstances_thenReturnsMappedDomainInstances() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, true);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.any(ConnectionTarget.class));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);

        StepVerifier.create(instanceService.listInstances())
                .expectNext(new RedisInstance(
                        LOCALHOST_INSTANCE_ID, "Local Redis", "localhost", DEFAULT_PORT, false, true,
                        RedisMode.STANDALONE, ConnectionStatus.CONNECTED))
                .verifyComplete();
    }

    @Test
    void givenTwoInstancesWithSameNameButDifferentEndpoints_whenListInstances_thenIdsDifferByEndpoint() {
        RedisInstanceProperties.Instance first = new RedisInstanceProperties.Instance(
                "Redis", HOST_A, DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties.Instance second = new RedisInstanceProperties.Instance(
                "Redis", HOST_B, SECONDARY_PORT, null, StringUtils.EMPTY, 0, false, false);
        Map<String, RedisInstanceProperties.Instance> configured = new LinkedHashMap<>();
        configured.put("0", first);
        configured.put("1", second);
        RedisInstanceProperties properties = new RedisInstanceProperties(configured);
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.any(ConnectionTarget.class));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);

        StepVerifier.create(instanceService.listInstances())
                .expectNext(new RedisInstance(
                        "host-a-6379-0", "Redis", HOST_A, DEFAULT_PORT, false, false, RedisMode.STANDALONE,
                        ConnectionStatus.CONNECTED))
                .expectNext(new RedisInstance(
                        "host-b-6380-0", "Redis", HOST_B, SECONDARY_PORT, false, false, RedisMode.STANDALONE,
                        ConnectionStatus.CONNECTED))
                .verifyComplete();
    }

    @Test
    void givenInstancesWithDoubleDigitKeys_whenListInstances_thenOrderedNumericallyNotLexically() {
        RedisInstanceProperties.Instance first = new RedisInstanceProperties.Instance(
                "First", HOST_A, DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties.Instance second = new RedisInstanceProperties.Instance(
                "Second", HOST_B, DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        Map<String, RedisInstanceProperties.Instance> configured = new LinkedHashMap<>();
        configured.put("10", second);
        configured.put("2", first);
        RedisInstanceProperties properties = new RedisInstanceProperties(configured);
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.any(ConnectionTarget.class));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);

        StepVerifier.create(instanceService.listInstances())
                .expectNext(new RedisInstance(
                        "host-a-6379-0", "First", HOST_A, DEFAULT_PORT, false, false, RedisMode.STANDALONE,
                        ConnectionStatus.CONNECTED))
                .expectNext(new RedisInstance(
                        "host-b-6379-0", "Second", HOST_B, DEFAULT_PORT, false, false, RedisMode.STANDALONE,
                        ConnectionStatus.CONNECTED))
                .verifyComplete();
    }

    @Test
    void givenInstanceWithNonNumericKey_whenListInstances_thenSortedAfterNumericKeys() {
        RedisInstanceProperties.Instance numbered = new RedisInstanceProperties.Instance(
                "Numbered", HOST_A, DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties.Instance named = new RedisInstanceProperties.Instance(
                "Named", HOST_B, DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        Map<String, RedisInstanceProperties.Instance> configured = new LinkedHashMap<>();
        configured.put("not-a-number", named);
        configured.put("0", numbered);
        RedisInstanceProperties properties = new RedisInstanceProperties(configured);
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.any(ConnectionTarget.class));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);

        StepVerifier.create(instanceService.listInstances())
                .expectNext(new RedisInstance(
                        "host-a-6379-0", "Numbered", HOST_A, DEFAULT_PORT, false, false, RedisMode.STANDALONE,
                        ConnectionStatus.CONNECTED))
                .expectNext(new RedisInstance(
                        "host-b-6379-0", "Named", HOST_B, DEFAULT_PORT, false, false, RedisMode.STANDALONE,
                        ConnectionStatus.CONNECTED))
                .verifyComplete();
    }

    @Test
    void givenTwoInstancesWithNonNumericKeys_whenListInstances_thenTieBrokenAlphabeticallyByKey() {
        RedisInstanceProperties.Instance staging = new RedisInstanceProperties.Instance(
                "Staging", HOST_A, DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties.Instance prod = new RedisInstanceProperties.Instance(
                "Prod", HOST_B, DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        Map<String, RedisInstanceProperties.Instance> configured = new LinkedHashMap<>();
        configured.put("staging", staging);
        configured.put("prod", prod);
        RedisInstanceProperties properties = new RedisInstanceProperties(configured);
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.any(ConnectionTarget.class));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);

        StepVerifier.create(instanceService.listInstances())
                .expectNext(new RedisInstance(
                        "host-b-6379-0", "Prod", HOST_B, DEFAULT_PORT, false, false, RedisMode.STANDALONE,
                        ConnectionStatus.CONNECTED))
                .expectNext(new RedisInstance(
                        "host-a-6379-0", "Staging", HOST_A, DEFAULT_PORT, false, false, RedisMode.STANDALONE,
                        ConnectionStatus.CONNECTED))
                .verifyComplete();
    }

    @Test
    void givenNoConfiguredInstances_whenListInstances_thenReturnsEmptyFlux() {
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of());
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);

        StepVerifier.create(instanceService.listInstances()).verifyComplete();

        Mockito.verifyNoInteractions(connectionManager);
    }

    @Test
    void givenDuplicateInstanceIds_whenConstructed_thenThrowsIllegalStateException() {
        RedisInstanceProperties.Instance first = new RedisInstanceProperties.Instance(
                "First", HOST_A, DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties.Instance duplicate = new RedisInstanceProperties.Instance(
                "Duplicate", HOST_A, DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", first, "1", duplicate));

        Assertions.assertThatThrownBy(() -> new InstanceServiceImpl(properties, connectionManager))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Duplicate Redis instance ID detected");
    }

    @Test
    void givenReachableStandaloneInstance_whenTestConnection_thenReturnsResultWithParsedVersionModeAndDatabases() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("PONG")).when(reactiveCommands).ping();
        Mockito.doReturn(Mono.just("# Server\r\nredis_version:7.2.4\r\nredis_mode:standalone\r\n"))
                .when(reactiveCommands)
                .info(INFO_SERVER_SECTION);
        Mockito.doReturn(Mono.just(Map.of(CONFIG_DATABASES_KEY, "16")))
                .when(reactiveCommands)
                .configGet(CONFIG_DATABASES_KEY);

        StepVerifier.create(instanceService.testConnection(LOCALHOST_INSTANCE_ID))
                .assertNext(result -> {
                    Assertions.assertThat(result.success()).isTrue();
                    Assertions.assertThat(result.latencyMs()).isGreaterThanOrEqualTo(0L);
                    Assertions.assertThat(result.version()).isEqualTo("7.2.4");
                    Assertions.assertThat(result.mode()).isEqualTo(RedisMode.STANDALONE);
                    Assertions.assertThat(result.databases()).isEqualTo(16);
                })
                .verifyComplete();
    }

    @Test
    void givenClusterModeAndRestrictedConfigGet_whenTestConnection_thenFallsBackToDefaultDatabases() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("PONG")).when(reactiveCommands).ping();
        Mockito.doReturn(Mono.just("redis_version:7.0.1\nredis_mode:cluster\nno_colon_line\n"))
                .when(reactiveCommands)
                .info(INFO_SERVER_SECTION);
        Mockito.doReturn(Mono.error(new IllegalStateException("ERR unknown command 'CONFIG'")))
                .when(reactiveCommands)
                .configGet(CONFIG_DATABASES_KEY);

        StepVerifier.create(instanceService.testConnection(LOCALHOST_INSTANCE_ID))
                .assertNext(result -> {
                    Assertions.assertThat(result.success()).isTrue();
                    Assertions.assertThat(result.version()).isEqualTo("7.0.1");
                    Assertions.assertThat(result.mode()).isEqualTo(RedisMode.CLUSTER);
                    Assertions.assertThat(result.databases()).isEqualTo(16);
                })
                .verifyComplete();
    }

    @Test
    void givenSentinelModeAndNonNumericDatabasesConfig_whenTestConnection_thenFallsBackToDefaultDatabases() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("PONG")).when(reactiveCommands).ping();
        Mockito.doReturn(Mono.just("redis_mode:sentinel\n"))
                .when(reactiveCommands)
                .info(INFO_SERVER_SECTION);
        Mockito.doReturn(Mono.just(Map.of(CONFIG_DATABASES_KEY, "invalid")))
                .when(reactiveCommands)
                .configGet(CONFIG_DATABASES_KEY);

        StepVerifier.create(instanceService.testConnection(LOCALHOST_INSTANCE_ID))
                .assertNext(result -> {
                    Assertions.assertThat(result.success()).isTrue();
                    Assertions.assertThat(result.version()).isEqualTo("unknown");
                    Assertions.assertThat(result.mode()).isEqualTo(RedisMode.SENTINEL);
                    Assertions.assertThat(result.databases()).isEqualTo(16);
                })
                .verifyComplete();
    }

    @Test
    void givenBlankInfoAndMissingDatabasesKey_whenTestConnection_thenUsesFallbackDefaults() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("PONG")).when(reactiveCommands).ping();
        Mockito.doReturn(Mono.just(StringUtils.EMPTY))
                .when(reactiveCommands)
                .info(INFO_SERVER_SECTION);
        Mockito.doReturn(Mono.just(Map.of()))
                .when(reactiveCommands)
                .configGet(CONFIG_DATABASES_KEY);

        StepVerifier.create(instanceService.testConnection(LOCALHOST_INSTANCE_ID))
                .assertNext(result -> {
                    Assertions.assertThat(result.success()).isTrue();
                    Assertions.assertThat(result.version()).isEqualTo("unknown");
                    Assertions.assertThat(result.mode()).isEqualTo(RedisMode.STANDALONE);
                    Assertions.assertThat(result.databases()).isEqualTo(16);
                })
                .verifyComplete();
    }

    @Test
    void givenUnknownInstanceId_whenTestConnection_thenEmitsInstanceNotFoundException() {
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of());
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);

        StepVerifier.create(instanceService.testConnection(UNKNOWN_INSTANCE_ID))
                .expectError(InstanceNotFoundException.class)
                .verify();

        Mockito.verifyNoInteractions(connectionManager);
    }

    @Test
    void givenUnreachableInstance_whenTestConnection_thenEmitsConnectionException() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);
        Mockito.doReturn(Mono.error(new RedisConnectionException("Connection refused")))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));

        StepVerifier.create(instanceService.testConnection(LOCALHOST_INSTANCE_ID))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(ConnectionException.class)
                        .hasMessageContaining("Redis connection unavailable")
                        .hasCauseInstanceOf(RedisConnectionException.class))
                .verify();
    }

    @Test
    void givenConnectionFailureWithoutDetailMessage_whenTestConnection_thenUsesSafeReasonInConnectionException() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);
        Mockito.doReturn(Mono.error(new TimeoutException()))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));

        StepVerifier.create(instanceService.testConnection(LOCALHOST_INSTANCE_ID))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(ConnectionException.class)
                        .hasMessageContaining("Operation timed out"))
                .verify();
    }

    @Test
    void givenEmptyInfoAndEmptyConfigGetStreams_whenTestConnection_thenFallsBackToDefaultMetadata() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("PONG")).when(reactiveCommands).ping();
        Mockito.doReturn(Mono.empty()).when(reactiveCommands).info(INFO_SERVER_SECTION);
        Mockito.doReturn(Mono.empty()).when(reactiveCommands).configGet(CONFIG_DATABASES_KEY);

        StepVerifier.create(instanceService.testConnection(LOCALHOST_INSTANCE_ID))
                .assertNext(result -> {
                    Assertions.assertThat(result.success()).isTrue();
                    Assertions.assertThat(result.version()).isEqualTo("unknown");
                    Assertions.assertThat(result.mode()).isEqualTo(RedisMode.STANDALONE);
                    Assertions.assertThat(result.databases()).isEqualTo(16);
                })
                .verifyComplete();
    }

    @Test
    void givenExistingRediBoardExceptionFromDownstream_whenTestConnection_thenPropagatesWithoutReWrapping() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);
        ConnectionException original =
                new ConnectionException(LOCALHOST_INSTANCE_ID, "Already mapped", new IllegalStateException("root"));
        Mockito.doReturn(Mono.error(original))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));

        StepVerifier.create(instanceService.testConnection(LOCALHOST_INSTANCE_ID))
                .expectErrorSatisfies(error -> Assertions.assertThat(error).isSameAs(original))
                .verify();
    }

    @Test
    void givenKnownInstanceAndValidDatabase_whenResolveTarget_thenReturnsDatabaseScopedTarget() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);
        ConnectionTarget expected =
                new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 4, false);

        ConnectionTarget target = instanceService.resolveTarget(LOCALHOST_INSTANCE_ID, 4);

        Assertions.assertThat(target).usingRecursiveComparison().isEqualTo(expected);
    }

    @Test
    void givenUnknownInstance_whenResolveTarget_thenThrowsInstanceNotFoundException() {
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of());
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);

        Assertions.assertThatThrownBy(() -> instanceService.resolveTarget(UNKNOWN_INSTANCE_ID, 0))
                .isInstanceOf(InstanceNotFoundException.class);
    }

    @Test
    void givenWritableInstance_whenResolveWritableTarget_thenReturnsDatabaseScopedTarget() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);
        ConnectionTarget expected =
                new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 2, false);

        ConnectionTarget target = instanceService.resolveWritableTarget(LOCALHOST_INSTANCE_ID, 2);

        Assertions.assertThat(target).usingRecursiveComparison().isEqualTo(expected);
    }

    @Test
    void givenReadOnlyInstance_whenResolveWritableTarget_thenThrowsReadOnlyInstanceException() {
        RedisInstanceProperties.Instance configured = new RedisInstanceProperties.Instance(
                "ReadOnly Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, true);
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of("0", configured));
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);

        Assertions.assertThatThrownBy(() -> instanceService.resolveWritableTarget(LOCALHOST_INSTANCE_ID, 0))
                .isInstanceOf(ReadOnlyInstanceException.class)
                .hasMessageContaining(LOCALHOST_INSTANCE_ID);
    }

    @Test
    void givenUnknownInstance_whenResolveWritableTarget_thenThrowsInstanceNotFoundException() {
        RedisInstanceProperties properties = new RedisInstanceProperties(Map.of());
        InstanceServiceImpl instanceService = new InstanceServiceImpl(properties, connectionManager);

        Assertions.assertThatThrownBy(() -> instanceService.resolveWritableTarget(UNKNOWN_INSTANCE_ID, 0))
                .isInstanceOf(InstanceNotFoundException.class);
    }
}
