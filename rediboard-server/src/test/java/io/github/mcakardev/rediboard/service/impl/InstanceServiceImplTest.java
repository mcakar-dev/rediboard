package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.RedisConnectionManager;
import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import java.util.LinkedHashMap;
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
class InstanceServiceImplTest {

    private static final int DEFAULT_PORT = 6379;
    private static final int SECONDARY_PORT = 6380;
    private static final String HOST_A = "host-a";
    private static final String HOST_B = "host-b";

    @Mock
    private RedisConnectionManager connectionManager;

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
                        "localhost-6379-0", "Local Redis", "localhost", DEFAULT_PORT, false, true,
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
}
