package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.RedisConnectionManager;
import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.util.SlugUtils;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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
        List<RedisInstanceProperties.Instance> sortedInstances = properties.instances().entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, RedisInstanceProperties.Instance>>comparingInt(
                                entry -> parseIndex(entry.getKey()))
                        .thenComparing(Map.Entry::getKey))
                .map(Map.Entry::getValue)
                .toList();

        return Flux.fromIterable(sortedInstances).flatMapSequential(this::toDomain);
    }

    private static int parseIndex(String key) {
        try {
            return Integer.parseInt(key);
        } catch (NumberFormatException ex) {
            return Integer.MAX_VALUE;
        }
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
