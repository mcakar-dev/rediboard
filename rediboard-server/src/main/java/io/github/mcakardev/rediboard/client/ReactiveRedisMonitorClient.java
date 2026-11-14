package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.enums.RedisInfoSection;
import reactor.core.publisher.Mono;

public interface ReactiveRedisMonitorClient {

    Mono<String> fetchInfo(ConnectionTarget target, RedisInfoSection section);
}
