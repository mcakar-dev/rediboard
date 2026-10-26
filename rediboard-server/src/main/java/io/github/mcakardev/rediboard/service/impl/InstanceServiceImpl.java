package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.RedisConnectionManager;
import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.exception.ReadOnlyInstanceException;
import io.github.mcakardev.rediboard.exception.RediBoardException;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ConnectionTestResult;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.util.SlugUtils;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.time.Duration;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Service
public class InstanceServiceImpl implements InstanceService {

    private static final String DUPLICATE_INSTANCE_MESSAGE_PREFIX = "Duplicate Redis instance ID detected: ";
    private static final String PROPERTIES_NULL_MESSAGE = "properties must not be null";
    private static final String CONNECTION_MANAGER_NULL_MESSAGE = "connectionManager must not be null";
    private static final String INFO_SERVER_SECTION = "server";
    private static final String REDIS_VERSION_KEY = "redis_version";
    private static final String REDIS_MODE_KEY = "redis_mode";
    private static final String UNKNOWN_VERSION = "unknown";
    private static final String CONFIG_DATABASES_KEY = "databases";
    private static final int DEFAULT_DATABASES = 16;
    private static final char INFO_KEY_VALUE_SEPARATOR = ':';
    private static final String LINE_SPLIT_REGEX = "\\R";
    private static final Duration TEST_TIMEOUT = Duration.ofSeconds(5);
    private static final Comparator<Map.Entry<String, RedisInstanceProperties.Instance>> ENTRY_COMPARATOR =
            Comparator.<Map.Entry<String, RedisInstanceProperties.Instance>>comparingInt(
                            entry -> parseIndex(entry.getKey()))
                    .thenComparing(Map.Entry::getKey);

    private final RedisConnectionManager connectionManager;
    private final List<RedisInstanceProperties.Instance> sortedInstances;
    private final Map<String, RedisInstanceProperties.Instance> instancesById;

    public InstanceServiceImpl(RedisInstanceProperties properties, RedisConnectionManager connectionManager) {
        this.connectionManager = Objects.requireNonNull(connectionManager, CONNECTION_MANAGER_NULL_MESSAGE);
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
        long startNanos = System.nanoTime();
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> pingAndFetchMetadata(commands, startNanos))
                .timeout(TEST_TIMEOUT)
                .onErrorMap(ex -> ex instanceof RediBoardException
                        ? ex
                        : new ConnectionException(instanceId, resolveErrorMessage(ex), ex));
    }

    private static Mono<ConnectionTestResult> pingAndFetchMetadata(
            RedisReactiveCommands<String, String> commands, long startNanos) {
        return commands.ping()
                .then(Mono.fromSupplier(() -> Duration.ofNanos(System.nanoTime() - startNanos).toMillis()))
                .flatMap(latencyMs -> Mono.zip(
                                commands.info(INFO_SERVER_SECTION).defaultIfEmpty(StringUtils.EMPTY),
                                fetchDatabaseCount(commands).defaultIfEmpty(DEFAULT_DATABASES))
                        .map(tuple -> toTestResult(latencyMs, tuple.getT1(), tuple.getT2())));
    }

    private static Mono<Integer> fetchDatabaseCount(RedisReactiveCommands<String, String> commands) {
        return commands.configGet(CONFIG_DATABASES_KEY)
                .map(InstanceServiceImpl::parseDatabasesConfig)
                .onErrorResume(RuntimeException.class, ex -> {
                    log.debug("Falling back to default database count after CONFIG GET failure: {}", ex.getMessage());
                    return Mono.just(DEFAULT_DATABASES);
                });
    }

    private static int parseDatabasesConfig(Map<String, String> config) {
        String rawValue = config.get(CONFIG_DATABASES_KEY);
        if (StringUtils.isBlank(rawValue)) {
            return DEFAULT_DATABASES;
        }
        try {
            return Integer.parseInt(rawValue.trim());
        } catch (NumberFormatException ex) {
            log.debug(
                    "Failed to parse Redis databases configuration '{}', falling back to default: {}",
                    rawValue,
                    ex.getMessage());
            return DEFAULT_DATABASES;
        }
    }

    private static ConnectionTestResult toTestResult(long latencyMs, String serverInfo, int databases) {
        Map<String, String> parsed = parseInfoFields(serverInfo);
        String version = parsed.getOrDefault(REDIS_VERSION_KEY, UNKNOWN_VERSION);
        RedisMode mode = parseRedisMode(parsed.get(REDIS_MODE_KEY));
        return new ConnectionTestResult(true, latencyMs, version, mode, databases);
    }

    private static Map<String, String> parseInfoFields(String infoSection) {
        if (StringUtils.isBlank(infoSection)) {
            return Map.of();
        }
        Map<String, String> fields = new LinkedHashMap<>();
        for (String line : infoSection.split(LINE_SPLIT_REGEX)) {
            int separatorIndex = line.indexOf(INFO_KEY_VALUE_SEPARATOR);
            if (separatorIndex > 0) {
                String key = line.substring(0, separatorIndex).trim();
                String value = line.substring(separatorIndex + 1).trim();
                fields.put(key, value);
            }
        }
        return fields;
    }

    private static RedisMode parseRedisMode(String rawMode) {
        if (StringUtils.isBlank(rawMode)) {
            return RedisMode.STANDALONE;
        }
        String normalized = rawMode.trim().toUpperCase(Locale.ROOT);
        if (RedisMode.CLUSTER.name().equals(normalized)) {
            return RedisMode.CLUSTER;
        }
        if (RedisMode.SENTINEL.name().equals(normalized)) {
            return RedisMode.SENTINEL;
        }
        return RedisMode.STANDALONE;
    }

    private static String resolveErrorMessage(Throwable ex) {
        return StringUtils.isBlank(ex.getMessage()) ? ex.getClass().getSimpleName() : ex.getMessage();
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
