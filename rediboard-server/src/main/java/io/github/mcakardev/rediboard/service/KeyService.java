package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import reactor.core.publisher.Mono;

public interface KeyService {

    Mono<KeyScanPage> scanKeys(String instanceId, int database, KeyScanQuery query);
}
