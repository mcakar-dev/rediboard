package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.InstanceConnectionProbe;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisInstanceClient implements ReactiveRedisInstanceClient {

    private static final String TARGET_NULL_MESSAGE = "target must not be null";
    private static final String INFO_SERVER_SECTION = "server";
    private static final String CONFIG_DATABASES_KEY = "databases";
    private static final int DEFAULT_DATABASES = 16;

    private final RedisConnectionManager connectionManager;

    @Override
    public Mono<ConnectionStatus> checkStatus(ConnectionTarget target) {
        Objects.requireNonNull(target, TARGET_NULL_MESSAGE);
        return connectionManager.checkStatus(target);
    }

    @Override
    public Mono<InstanceConnectionProbe> probeConnection(ConnectionTarget target) {
        Objects.requireNonNull(target, TARGET_NULL_MESSAGE);
        return Mono.defer(() -> {
            long startNanos = System.nanoTime();
            return connectionManager
                    .getConnection(target)
                    .flatMap(commands -> pingAndFetchMetadata(commands, startNanos));
        });
    }

    private static Mono<InstanceConnectionProbe> pingAndFetchMetadata(
            RedisReactiveCommands<String, String> commands, long startNanos) {
        return commands.ping()
                .then(Mono.fromSupplier(() -> Duration.ofNanos(System.nanoTime() - startNanos).toMillis()))
                .flatMap(latencyMs -> Mono.zip(
                                commands.info(INFO_SERVER_SECTION).defaultIfEmpty(StringUtils.EMPTY),
                                fetchDatabaseCount(commands).defaultIfEmpty(DEFAULT_DATABASES))
                        .map(tuple -> new InstanceConnectionProbe(latencyMs, tuple.getT1(), tuple.getT2())));
    }

    private static Mono<Integer> fetchDatabaseCount(RedisReactiveCommands<String, String> commands) {
        return commands.configGet(CONFIG_DATABASES_KEY)
                .map(LettuceReactiveRedisInstanceClient::parseDatabasesConfig)
                .onErrorResume(RedisCommandExecutionException.class, ex -> {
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
            int parsed = Integer.parseInt(rawValue.trim());
            return parsed > 0 ? parsed : DEFAULT_DATABASES;
        } catch (NumberFormatException ex) {
            log.debug(
                    "Failed to parse Redis databases configuration '{}', falling back to default: {}",
                    rawValue,
                    ex.getMessage());
            return DEFAULT_DATABASES;
        }
    }
}
