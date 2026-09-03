package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.RedisConnectionManager;
import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class InstanceServiceImplTest {

    @Mock
    private RedisInstanceProperties properties;

    @Mock
    private RedisConnectionManager connectionManager;

    private InstanceServiceImpl instanceService;

    @BeforeEach
    void setUp() {
        instanceService = new InstanceServiceImpl(properties, connectionManager);
    }

    @Test
    void givenConfiguredInstances_whenListInstances_thenReturnsMappedDomainInstances() {
        RedisInstanceProperties.Instance configured =
                new RedisInstanceProperties.Instance("Local Redis", "localhost", 6379, "", 0, false, true);
        Mockito.doReturn(Map.of("0", configured)).when(properties).instances();
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.any(RedisInstanceProperties.Instance.class));

        StepVerifier.create(instanceService.listInstances())
                .expectNext(new RedisInstance(
                        "localhost-6379-0", "Local Redis", "localhost", 6379, false, true, RedisMode.STANDALONE,
                        ConnectionStatus.CONNECTED))
                .verifyComplete();
    }

    @Test
    void givenTwoInstancesWithSameNameButDifferentEndpoints_whenListInstances_thenIdsDifferByEndpoint() {
        RedisInstanceProperties.Instance first =
                new RedisInstanceProperties.Instance("Redis", "host-a", 6379, "", 0, false, false);
        RedisInstanceProperties.Instance second =
                new RedisInstanceProperties.Instance("Redis", "host-b", 6380, "", 0, false, false);
        Map<String, RedisInstanceProperties.Instance> configured = new LinkedHashMap<>();
        configured.put("0", first);
        configured.put("1", second);
        Mockito.doReturn(configured).when(properties).instances();
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.any(RedisInstanceProperties.Instance.class));

        StepVerifier.create(instanceService.listInstances().map(RedisInstance::id))
                .expectNext("host-a-6379-0")
                .expectNext("host-b-6380-0")
                .verifyComplete();
    }

    @Test
    void givenInstancesWithDoubleDigitKeys_whenListInstances_thenOrderedNumericallyNotLexically() {
        RedisInstanceProperties.Instance first =
                new RedisInstanceProperties.Instance("First", "host-a", 6379, "", 0, false, false);
        RedisInstanceProperties.Instance second =
                new RedisInstanceProperties.Instance("Second", "host-b", 6379, "", 0, false, false);
        Map<String, RedisInstanceProperties.Instance> configured = new LinkedHashMap<>();
        configured.put("10", second);
        configured.put("2", first);
        Mockito.doReturn(configured).when(properties).instances();
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.any(RedisInstanceProperties.Instance.class));

        StepVerifier.create(instanceService.listInstances().map(RedisInstance::name))
                .expectNext("First")
                .expectNext("Second")
                .verifyComplete();
    }

    @Test
    void givenInstanceWithNonNumericKey_whenListInstances_thenSortedAfterNumericKeys() {
        RedisInstanceProperties.Instance numbered =
                new RedisInstanceProperties.Instance("Numbered", "host-a", 6379, "", 0, false, false);
        RedisInstanceProperties.Instance named =
                new RedisInstanceProperties.Instance("Named", "host-b", 6379, "", 0, false, false);
        Map<String, RedisInstanceProperties.Instance> configured = new LinkedHashMap<>();
        configured.put("not-a-number", named);
        configured.put("0", numbered);
        Mockito.doReturn(configured).when(properties).instances();
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.any(RedisInstanceProperties.Instance.class));

        StepVerifier.create(instanceService.listInstances().map(RedisInstance::name))
                .expectNext("Numbered")
                .expectNext("Named")
                .verifyComplete();
    }

    @Test
    void givenTwoInstancesWithNonNumericKeys_whenListInstances_thenTieBrokenAlphabeticallyByKey() {
        RedisInstanceProperties.Instance staging =
                new RedisInstanceProperties.Instance("Staging", "host-a", 6379, "", 0, false, false);
        RedisInstanceProperties.Instance prod =
                new RedisInstanceProperties.Instance("Prod", "host-b", 6379, "", 0, false, false);
        Map<String, RedisInstanceProperties.Instance> configured = new LinkedHashMap<>();
        configured.put("staging", staging);
        configured.put("prod", prod);
        Mockito.doReturn(configured).when(properties).instances();
        Mockito.doReturn(Mono.just(ConnectionStatus.CONNECTED))
                .when(connectionManager)
                .checkStatus(Mockito.any(RedisInstanceProperties.Instance.class));

        StepVerifier.create(instanceService.listInstances().map(RedisInstance::name))
                .expectNext("Prod")
                .expectNext("Staging")
                .verifyComplete();
    }

    @Test
    void givenNoConfiguredInstances_whenListInstances_thenReturnsEmptyFlux() {
        Mockito.doReturn(Map.of()).when(properties).instances();

        StepVerifier.create(instanceService.listInstances()).verifyComplete();
    }
}
