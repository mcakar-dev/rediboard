package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.config.AppVersionProvider;
import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.model.domain.SystemConfig;
import io.github.mcakardev.rediboard.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class SystemConfigServiceImpl implements SystemConfigService {

    private final CliSafetyProperties cliSafetyProperties;
    private final AppVersionProvider appVersionProvider;

    @Override
    public Mono<SystemConfig> getConfig() {
        return Mono.just(new SystemConfig(cliSafetyProperties.enabled(), appVersionProvider.getVersion()));
    }
}
