package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisMonitorClient;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.RedisInstanceInfo;
import io.github.mcakardev.rediboard.model.domain.RedisMetricsSnapshot;
import io.github.mcakardev.rediboard.model.enums.RedisInfoSection;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.MonitoringService;
import io.github.mcakardev.rediboard.service.support.ReactiveServiceExecutor;
import io.github.mcakardev.rediboard.service.support.RedisInfoParser;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Service
public class MonitoringServiceImpl implements MonitoringService {

    private static final int DEFAULT_DATABASE_INDEX = 0;
    private static final String INVALID_INTERVAL_MESSAGE =
            "rediboard.monitoring.metrics-interval must be a positive duration";

    private final InstanceService instanceService;
    private final ReactiveRedisMonitorClient monitorClient;
    private final RedisInfoParser infoParser;
    private final Duration metricsInterval;
    private final ConcurrentMap<String, Flux<RedisMetricsSnapshot>> sharedStreams = new ConcurrentHashMap<>();

    public MonitoringServiceImpl(
            InstanceService instanceService,
            ReactiveRedisMonitorClient monitorClient,
            RedisInfoParser infoParser,
            @Value("${rediboard.monitoring.metrics-interval:5s}") Duration metricsInterval) {
        if (metricsInterval == null || metricsInterval.isZero() || metricsInterval.isNegative()) {
            throw new IllegalArgumentException(INVALID_INTERVAL_MESSAGE);
        }
        this.instanceService = instanceService;
        this.monitorClient = monitorClient;
        this.infoParser = infoParser;
        this.metricsInterval = metricsInterval;
    }

    @Override
    public Mono<RedisInstanceInfo> getInstanceInfo(String instanceId, String section) {
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveTarget(instanceId, DEFAULT_DATABASE_INDEX);
            RedisInfoSection resolvedSection = RedisInfoSection.fromValue(section);
            Mono<RedisInstanceInfo> operation = monitorClient
                    .fetchInfo(target, resolvedSection)
                    .map(rawInfo -> infoParser.parseInstanceInfo(instanceId, rawInfo, Instant.now()));
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, operation);
        });
    }

    @Override
    public Flux<RedisMetricsSnapshot> streamInstanceMetrics(String instanceId) {
        ConnectionTarget target;
        try {
            target = instanceService.resolveTarget(instanceId, DEFAULT_DATABASE_INDEX);
        } catch (InstanceNotFoundException ex) {
            return Flux.error(ex);
        }
        return sharedStreams.computeIfAbsent(instanceId, id -> createSharedMetricsStream(id, target));
    }

    private Flux<RedisMetricsSnapshot> createSharedMetricsStream(String instanceId, ConnectionTarget target) {
        return Flux.interval(Duration.ZERO, metricsInterval)
                .concatMap(tick -> fetchSingleSnapshot(instanceId, target)
                        .onErrorResume(ex -> {
                            log.warn(
                                    "Failed to sample metrics for instance {}: {}",
                                    instanceId,
                                    ex.getMessage());
                            return Mono.empty();
                        }))
                .publish()
                .refCount(1);
    }

    private Mono<RedisMetricsSnapshot> fetchSingleSnapshot(String instanceId, ConnectionTarget target) {
        Mono<RedisMetricsSnapshot> operation = monitorClient
                .fetchInfo(target, RedisInfoSection.ALL)
                .map(rawInfo -> infoParser.parseMetricsSnapshot(rawInfo, Instant.now()));
        return ReactiveServiceExecutor.executeWithTimeout(instanceId, operation);
    }
}
