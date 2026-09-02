package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.RedisConnectionManager;
import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.util.SlugUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class InstanceServiceImpl implements InstanceService {

    private final RedisInstanceProperties properties;
    private final RedisConnectionManager connectionManager;

    @Override
    public Flux<RedisInstance> listInstances() {
        return Flux.fromIterable(properties.instances()).flatMapSequential(this::toDomain);
    }

    private Mono<RedisInstance> toDomain(RedisInstanceProperties.Instance instance) {
        return connectionManager
                .checkStatus(instance)
                .map(status -> RedisInstance.builder()
                        .id(SlugUtils.slugify(instance.identityKey()))
                        .name(instance.name())
                        .host(instance.host())
                        .port(instance.port())
                        .ssl(instance.ssl())
                        .readOnly(instance.readOnly())
                        .mode(RedisMode.STANDALONE)
                        .status(status)
                        .build());
    }
}
