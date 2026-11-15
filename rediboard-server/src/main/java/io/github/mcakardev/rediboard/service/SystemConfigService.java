package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.SystemConfig;
import reactor.core.publisher.Mono;

public interface SystemConfigService {

    Mono<SystemConfig> getConfig();
}
