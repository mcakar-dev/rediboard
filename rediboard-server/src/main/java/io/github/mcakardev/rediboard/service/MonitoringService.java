package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.RedisInstanceInfo;
import io.github.mcakardev.rediboard.model.domain.RedisMetricsSnapshot;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface MonitoringService {

    Mono<RedisInstanceInfo> getInstanceInfo(String instanceId, String section);

    Flux<RedisMetricsSnapshot> streamInstanceMetrics(String instanceId);
}
