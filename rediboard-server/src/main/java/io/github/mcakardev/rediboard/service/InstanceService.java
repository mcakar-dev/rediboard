package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ConnectionTestResult;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface InstanceService {

    Flux<RedisInstance> listInstances();

    Mono<ConnectionTestResult> testConnection(String instanceId);

    ConnectionTarget resolveTarget(String instanceId, int database);

    ConnectionTarget resolveWritableTarget(String instanceId, int database);
}
