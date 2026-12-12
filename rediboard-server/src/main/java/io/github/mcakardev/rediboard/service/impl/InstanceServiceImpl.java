package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisInstanceClient;
import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.exception.ReadOnlyInstanceException;
import io.github.mcakardev.rediboard.exception.RediBoardException;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ConnectionTestResult;
import io.github.mcakardev.rediboard.model.domain.InstanceConnectionProbe;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.support.ReactiveServiceExecutor;
import io.github.mcakardev.rediboard.service.support.RedisInfoParser;
import io.github.mcakardev.rediboard.util.SlugUtils;
import java.time.Duration;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Service
public class InstanceServiceImpl implements InstanceService {

    private static final String DUPLICATE_INSTANCE_MESSAGE_PREFIX = "Duplicate Redis instance ID detected: ";
    private static final String PROPERTIES_NULL_MESSAGE = "properties must not be null";
    private static final String INSTANCE_CLIENT_NULL_MESSAGE = "instanceClient must not be null";
    private static final String INFO_PARSER_NULL_MESSAGE = "infoParser must not be null";
    private static final String UNKNOWN_VERSION = "unknown";
    private static final Duration TEST_TIMEOUT = Duration.ofSeconds(5);
    private static final Comparator<Map.Entry<String, RedisInstanceProperties.Instance>> ENTRY_COMPARATOR =
            Comparator.<Map.Entry<String, RedisInstanceProperties.Instance>>comparingInt(
                            entry -> parseIndex(entry.getKey()))
                    .thenComparing(Map.Entry::getKey);

    private final ReactiveRedisInstanceClient instanceClient;
    private final RedisInfoParser infoParser;
    private final List<RedisInstanceProperties.Instance> sortedInstances;
    private final Map<String, RedisInstanceProperties.Instance> instancesById;

    public InstanceServiceImpl(
            RedisInstanceProperties properties,
            ReactiveRedisInstanceClient instanceClient,
            RedisInfoParser infoParser) {
        this.instanceClient = Objects.requireNonNull(instanceClient, INSTANCE_CLIENT_NULL_MESSAGE);
        this.infoParser = Objects.requireNonNull(infoParser, INFO_PARSER_NULL_MESSAGE);
        this.instancesById = indexAndSortInstances(
                Objects.requireNonNull(properties, PROPERTIES_NULL_MESSAGE));
        this.sortedInstances = List.copyOf(instancesById.values());
    }

    private static Map<String, RedisInstanceProperties.Instance> indexAndSortInstances(
            RedisInstanceProperties properties) {
        List<RedisInstanceProperties.Instance> sorted = properties.instances().entrySet().stream()
                .sorted(ENTRY_COMPARATOR)
                .map(Map.Entry::getValue)
                .toList();
        Map<String, RedisInstanceProperties.Instance> indexed = new LinkedHashMap<>();
        sorted.forEach(instance -> {
            String id = generateInstanceId(instance);
            if (indexed.put(id, instance) != null) {
                throw new IllegalStateException(DUPLICATE_INSTANCE_MESSAGE_PREFIX + id);
            }
        });
        return Collections.unmodifiableMap(indexed);
    }

    @Override
    public Flux<RedisInstance> listInstances() {
        return Flux.fromIterable(sortedInstances).flatMapSequential(this::toDomain);
    }

    @Override
    public Mono<ConnectionTestResult> testConnection(String instanceId) {
        RedisInstanceProperties.Instance instance = instancesById.get(instanceId);
        if (instance == null) {
            return Mono.error(new InstanceNotFoundException(instanceId));
        }
        return Mono.defer(() -> executeConnectionTest(instanceId, instance.toConnectionTarget()));
    }

    @Override
    public ConnectionTarget resolveTarget(String instanceId, int database) {
        return getConfiguredInstance(instanceId).toConnectionTarget(database);
    }

    @Override
    public ConnectionTarget resolveWritableTarget(String instanceId, int database) {
        RedisInstanceProperties.Instance instance = getConfiguredInstance(instanceId);
        if (instance.readOnly()) {
            throw new ReadOnlyInstanceException(instanceId);
        }
        return instance.toConnectionTarget(database);
    }

    private RedisInstanceProperties.Instance getConfiguredInstance(String instanceId) {
        RedisInstanceProperties.Instance instance = instancesById.get(instanceId);
        if (instance == null) {
            throw new InstanceNotFoundException(instanceId);
        }
        return instance;
    }

    private Mono<ConnectionTestResult> executeConnectionTest(String instanceId, ConnectionTarget target) {
        return instanceClient
                .probeConnection(target)
                .timeout(TEST_TIMEOUT)
                .map(this::toTestResult)
                .onErrorMap(ex -> ex instanceof RediBoardException
                        ? ex
                        : new ConnectionException(
                                instanceId, ReactiveServiceExecutor.resolveSafeConnectionReason(ex), ex));
    }

    private ConnectionTestResult toTestResult(InstanceConnectionProbe probe) {
        Map<String, String> parsed = infoParser.parseFields(probe.serverInfo());
        String version = parsed.getOrDefault(RedisInfoParser.REDIS_VERSION_KEY, UNKNOWN_VERSION);
        RedisMode mode = infoParser.parseRedisMode(parsed.get(RedisInfoParser.REDIS_MODE_KEY));
        return new ConnectionTestResult(true, probe.latencyMs(), version, mode, probe.databases());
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
        return instanceClient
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
