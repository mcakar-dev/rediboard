package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.RedisConnectionManager;
import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.util.SlugUtils;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Service
public class InstanceServiceImpl implements InstanceService {

    private static final String DUPLICATE_INSTANCE_MESSAGE_PREFIX = "Duplicate Redis instance ID detected: ";
    private static final String PROPERTIES_NULL_MESSAGE = "properties must not be null";
    private static final String CONNECTION_MANAGER_NULL_MESSAGE = "connectionManager must not be null";
    private static final Comparator<Map.Entry<String, RedisInstanceProperties.Instance>> ENTRY_COMPARATOR =
            Comparator.<Map.Entry<String, RedisInstanceProperties.Instance>>comparingInt(
                            entry -> parseIndex(entry.getKey()))
                    .thenComparing(Map.Entry::getKey);

    private final RedisConnectionManager connectionManager;
    private final List<RedisInstanceProperties.Instance> sortedInstances;

    public InstanceServiceImpl(RedisInstanceProperties properties, RedisConnectionManager connectionManager) {
        this.connectionManager = Objects.requireNonNull(connectionManager, CONNECTION_MANAGER_NULL_MESSAGE);
        this.sortedInstances = validateAndSortInstances(
                Objects.requireNonNull(properties, PROPERTIES_NULL_MESSAGE));
    }

    private static List<RedisInstanceProperties.Instance> validateAndSortInstances(
            RedisInstanceProperties properties) {
        List<RedisInstanceProperties.Instance> sorted = properties.instances().entrySet().stream()
                .sorted(ENTRY_COMPARATOR)
                .map(Map.Entry::getValue)
                .toList();
        Set<String> seenIds = new HashSet<>();
        sorted.forEach(instance -> {
            String id = generateInstanceId(instance);
            if (!seenIds.add(id)) {
                throw new IllegalStateException(DUPLICATE_INSTANCE_MESSAGE_PREFIX + id);
            }
        });
        return sorted;
    }

    @Override
    public Flux<RedisInstance> listInstances() {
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
                .checkStatus(instance.toConnectionTarget())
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
