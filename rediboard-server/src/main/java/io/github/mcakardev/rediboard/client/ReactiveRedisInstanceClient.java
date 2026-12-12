package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.InstanceConnectionProbe;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import reactor.core.publisher.Mono;

public interface ReactiveRedisInstanceClient {

    Mono<ConnectionStatus> checkStatus(ConnectionTarget target);

    Mono<InstanceConnectionProbe> probeConnection(ConnectionTarget target);
}
