package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.RedisConnectionManager;
import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.util.SlugUtils;
import jakarta.annotation.PostConstruct;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Service
@RequiredArgsConstructor
public class InstanceServiceImpl implements InstanceService {

    private static final String DUPLICATE_INSTANCE_MESSAGE_PREFIX = "Duplicate Redis instance ID detected: ";
    private static final Comparator<Map.Entry<String, RedisInstanceProperties.Instance>> ENTRY_COMPARATOR =
            Comparator.<Map.Entry<String, RedisInstanceProperties.Instance>>comparingInt(
                            entry -> parseIndex(entry.getKey()))
                    .thenComparing(Map.Entry::getKey);

    private final RedisInstanceProperties properties;
    private final RedisConnectionManager connectionManager;

    @PostConstruct
    public void validateUniqueInstanceIds() {
        Set<String> seenIds = new HashSet<>();
        properties.instances().values().forEach(instance -> {
            String id = generateInstanceId(instance);
            if (!seenIds.add(id)) {
                throw new IllegalStateException(DUPLICATE_INSTANCE_MESSAGE_PREFIX + id);
            }
        });
    }

    @Override
    public Flux<RedisInstance> listInstances() {
        List<RedisInstanceProperties.Instance> sortedInstances = properties.instances().entrySet().stream()
                .sorted(ENTRY_COMPARATOR)
                .map(Map.Entry::getValue)
                .toList();

        return Flux.fromIterable(sortedInstances).flatMapSequential(this::toDomain);
    }

    private static int parseIndex(String key) {
        try {
            return Integer.parseInt(key);
        } catch (NumberFormatException ex) {
            log.debug("Non-numeric Redis instance key '{}', sorting after numeric keys", key);
            return Integer.MAX_VALUE;
        }
    }

    private Mono<RedisInstance> toDomain(RedisInstanceProperties.Instance instance) {
        return connectionManager
                .checkStatus(instance)
                .map(status -> RedisInstance.builder()
                        .id(generateInstanceId(instance))
                        .name(instance.name())
                        .host(instance.host())
                        .port(instance.port())
                        .ssl(instance.ssl())
                        .readOnly(instance.readOnly())
                        .mode(RedisMode.STANDALONE)
                        .status(status)
                        .build());
    }

    private static String generateInstanceId(RedisInstanceProperties.Instance instance) {
        return SlugUtils.slugify(instance.identityKey());
    }
}
