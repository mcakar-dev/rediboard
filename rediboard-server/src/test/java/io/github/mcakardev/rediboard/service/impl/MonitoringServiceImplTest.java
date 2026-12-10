package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisMonitorClient;
import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.RedisInstanceInfo;
import io.github.mcakardev.rediboard.model.domain.RedisKeyspaceStats;
import io.github.mcakardev.rediboard.model.domain.RedisMetricsSnapshot;
import io.github.mcakardev.rediboard.model.enums.RedisInfoSection;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.support.RedisInfoParser;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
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
class MonitoringServiceImplTest {

    private static final String INSTANCE_ID = "localhost-6379-0";
    private static final String INSTANCE_NAME = "Local Redis";
    private static final String HOST = "localhost";
    private static final int PORT = 6379;
    private static final int DATABASE_ZERO = 0;
    private static final Duration METRICS_INTERVAL = Duration.ofSeconds(5);
    private static final String RAW_INFO = "# Server\r\nredis_version:7.2.4\r\n";
    private static final Instant SAMPLE_TIMESTAMP = Instant.parse("2026-11-04T19:00:00Z");

    @Mock
    private InstanceService instanceService;

    @Mock
    private ReactiveRedisMonitorClient monitorClient;

    @Mock
    private RedisInfoParser infoParser;

    private MonitoringServiceImpl monitoringService;

    @BeforeEach
    void setUp() {
        monitoringService = new MonitoringServiceImpl(
                instanceService, monitorClient, infoParser, METRICS_INTERVAL);
    }

    private static ConnectionTarget createTarget() {
        return new ConnectionTarget(INSTANCE_NAME, HOST, PORT, null, StringUtils.EMPTY, DATABASE_ZERO, false);
    }

    @Test
    void givenValidSection_whenGetInstanceInfo_thenResolvesTargetFetchesAndParsesInfo() {
        ConnectionTarget target = createTarget();
        RedisInstanceInfo mockInfo = RedisInstanceInfo.builder()
                .instanceId(INSTANCE_ID)
                .timestamp(SAMPLE_TIMESTAMP)
                .version("7.2.4")
                .keyspace(Map.of("db0", new RedisKeyspaceStats(10L, 1L, 100L)))
                .build();
        RedisInstanceInfo expectedInfo = RedisInstanceInfo.builder()
                .instanceId(INSTANCE_ID)
                .timestamp(SAMPLE_TIMESTAMP)
                .version("7.2.4")
                .keyspace(Map.of("db0", new RedisKeyspaceStats(10L, 1L, 100L)))
                .build();

        Mockito.doReturn(target).when(instanceService).resolveTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(RAW_INFO))
                .when(monitorClient)
                .fetchInfo(Mockito.any(ConnectionTarget.class), Mockito.any(RedisInfoSection.class));
        Mockito.doReturn(mockInfo)
                .when(infoParser)
                .parseInstanceInfo(Mockito.anyString(), Mockito.anyString(), Mockito.any(Instant.class));

        StepVerifier.create(monitoringService.getInstanceInfo(INSTANCE_ID, "server"))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedInfo))
                .verifyComplete();

        ArgumentCaptor<RedisInfoSection> sectionCaptor = ArgumentCaptor.forClass(RedisInfoSection.class);
        Mockito.verify(monitorClient).fetchInfo(Mockito.any(ConnectionTarget.class), sectionCaptor.capture());
        Assertions.assertThat(sectionCaptor.getValue()).isEqualTo(RedisInfoSection.SERVER);
    }

    @Test
    void givenInvalidSectionOrUnknownInstance_whenGetInstanceInfo_thenEmitsExpectedError() {
        Mockito.doReturn(createTarget()).when(instanceService).resolveTarget(Mockito.anyString(), Mockito.anyInt());

        StepVerifier.create(monitoringService.getInstanceInfo(INSTANCE_ID, "unsupported"))
                .expectError(IllegalArgumentException.class)
                .verify();

        Mockito.doThrow(new InstanceNotFoundException(INSTANCE_ID))
                .when(instanceService)
                .resolveTarget(Mockito.anyString(), Mockito.anyInt());

        StepVerifier.create(monitoringService.getInstanceInfo(INSTANCE_ID, "all"))
                .expectError(InstanceNotFoundException.class)
                .verify();
    }

    @Test
    void givenSubscribedClients_whenStreamInstanceMetrics_thenMulticastsSnapshotsAndRecoversFromTransientErrors() {
        ConnectionTarget target = createTarget();
        RedisMetricsSnapshot mockSnapshot = RedisMetricsSnapshot.builder()
                .timestamp(SAMPLE_TIMESTAMP)
                .uptimeSeconds(100L)
                .connectedClients(5L)
                .usedMemory(2048L)
                .usedMemoryHuman("2.00K")
                .opsPerSec(50L)
                .hitRate(0.8)
                .totalKeys(10L)
                .build();
        RedisMetricsSnapshot expectedSnapshot = RedisMetricsSnapshot.builder()
                .timestamp(SAMPLE_TIMESTAMP)
                .uptimeSeconds(100L)
                .connectedClients(5L)
                .usedMemory(2048L)
                .usedMemoryHuman("2.00K")
                .opsPerSec(50L)
                .hitRate(0.8)
                .totalKeys(10L)
                .build();

        Mockito.doReturn(target).when(instanceService).resolveTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(RAW_INFO))
                .doReturn(Mono.error(new IllegalStateException("Transient Redis timeout")))
                .doReturn(Mono.just(RAW_INFO))
                .when(monitorClient)
                .fetchInfo(Mockito.any(ConnectionTarget.class), Mockito.any(RedisInfoSection.class));
        Mockito.doReturn(mockSnapshot)
                .when(infoParser)
                .parseMetricsSnapshot(Mockito.anyString(), Mockito.any(Instant.class));

        StepVerifier.withVirtualTime(() -> reactor.core.publisher.Flux.merge(
                                monitoringService.streamInstanceMetrics(INSTANCE_ID).take(2),
                                monitoringService.streamInstanceMetrics(INSTANCE_ID).take(1)))
                .expectSubscription()
                .assertNext(firstClientA ->
                        Assertions.assertThat(firstClientA).usingRecursiveComparison().isEqualTo(expectedSnapshot))
                .thenAwait(METRICS_INTERVAL.multipliedBy(2))
                .assertNext(secondClientA ->
                        Assertions.assertThat(secondClientA).usingRecursiveComparison().isEqualTo(expectedSnapshot))
                .assertNext(secondClientB ->
                        Assertions.assertThat(secondClientB).usingRecursiveComparison().isEqualTo(expectedSnapshot))
                .verifyComplete();

        Mockito.verify(monitorClient, Mockito.times(3))
                .fetchInfo(Mockito.any(ConnectionTarget.class), Mockito.any(RedisInfoSection.class));
    }

    @Test
    void givenUnknownInstanceAndInvalidInterval_whenStreamOrConstruct_thenFailsFastWithoutLeakingStreams() {
        Assertions.assertThatThrownBy(() -> new MonitoringServiceImpl(
                        instanceService, monitorClient, infoParser, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("positive duration");
        Assertions.assertThatThrownBy(() -> new MonitoringServiceImpl(
                        instanceService, monitorClient, infoParser, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
        Assertions.assertThatThrownBy(() -> new MonitoringServiceImpl(
                        instanceService, monitorClient, infoParser, null))
                .isInstanceOf(IllegalArgumentException.class);

        Mockito.doThrow(new InstanceNotFoundException("unknown-id"))
                .when(instanceService)
                .resolveTarget(Mockito.anyString(), Mockito.anyInt());

        StepVerifier.create(monitoringService.streamInstanceMetrics("unknown-id"))
                .expectError(InstanceNotFoundException.class)
                .verify();

        Mockito.verifyNoInteractions(monitorClient);
    }
}
