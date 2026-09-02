package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import reactor.core.publisher.Flux;

public interface InstanceService {

    Flux<RedisInstance> listInstances();
}
