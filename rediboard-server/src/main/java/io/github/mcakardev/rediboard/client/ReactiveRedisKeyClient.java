package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import reactor.core.publisher.Mono;

public interface ReactiveRedisKeyClient {

    Mono<KeyScanPage> scanKeys(ConnectionTarget target, KeyScanQuery query);
}
