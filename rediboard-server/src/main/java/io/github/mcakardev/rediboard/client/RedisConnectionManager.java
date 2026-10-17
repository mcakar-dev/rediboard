package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.lettuce.core.RedisConnectionException;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeoutException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisConnectionManager {

    private static final long CACHE_TTL_DAYS = 36_500L;
    static final Duration SUCCESS_CACHE_TTL = Duration.ofDays(CACHE_TTL_DAYS);
    static final Duration FAILURE_RETRY_COOLDOWN = Duration.ofSeconds(5);
    static final Duration STATUS_CHECK_TIMEOUT = Duration.ofSeconds(2);
    static final Duration STATUS_CACHE_TTL = Duration.ofSeconds(5);

    private final RedisClientFactory clientFactory;
    private final Map<String, Mono<LettuceConnection>> connections = new ConcurrentHashMap<>();
    private final Map<String, LettuceConnection> activeConnections = new ConcurrentHashMap<>();
    private final Map<String, CachedStatus> statusCache = new ConcurrentHashMap<>();
    private volatile boolean shuttingDown;

    private record CachedStatus(ConnectionStatus status, Instant expiry) {}

    public Mono<RedisReactiveCommands<String, String>> getConnection(RedisInstanceProperties.Instance instance) {
        return connections
                .computeIfAbsent(instance.identityKey(), key -> createCachedConnection(instance))
                .map(lettuceConnection -> lettuceConnection.connection().reactive());
    }

    public Mono<ConnectionStatus> checkStatus(RedisInstanceProperties.Instance instance) {
        CachedStatus cached = statusCache.get(instance.identityKey());
        if (cached != null && Instant.now().isBefore(cached.expiry())) {
            return Mono.just(cached.status());
        }
        return fetchStatus(instance)
                .doOnNext(status -> statusCache.put(
                        instance.identityKey(),
                        new CachedStatus(status, Instant.now().plus(STATUS_CACHE_TTL))));
    }

    private Mono<ConnectionStatus> fetchStatus(RedisInstanceProperties.Instance instance) {
        return getConnection(instance)
                .flatMap(RedisReactiveCommands::ping)
                .timeout(STATUS_CHECK_TIMEOUT)
                .map(pong -> ConnectionStatus.CONNECTED)
                .onErrorResume(TimeoutException.class, ex -> {
                    log.debug("Status check timed out for Redis instance {}", instance.name());
                    return Mono.just(ConnectionStatus.DISCONNECTED);
                })
                .onErrorResume(RedisConnectionException.class, ex -> {
                    log.debug("Redis instance {} is disconnected: {}", instance.name(), ex.getMessage());
                    return Mono.just(ConnectionStatus.DISCONNECTED);
                })
                .onErrorResume(RuntimeException.class, ex -> {
                    log.warn("Unexpected error checking status for Redis instance {}: {}", instance.name(), ex.getMessage());
                    return Mono.just(ConnectionStatus.ERROR);
                });
    }

    @PreDestroy
    public void shutdown() {
        shuttingDown = true;
        statusCache.clear();
        activeConnections.values().forEach(this::closeQuietly);
        activeConnections.clear();
        connections.clear();
    }

    private void closeQuietly(LettuceConnection lettuceConnection) {
        try {
            lettuceConnection.close();
        } catch (RuntimeException ex) {
            log.error("Failed to close Redis connection during shutdown", ex);
        }
    }

    void registerConnection(RedisInstanceProperties.Instance instance, LettuceConnection connection) {
        LettuceConnection previous = activeConnections.put(instance.identityKey(), connection);
        if (previous != null) {
            closeQuietly(previous);
        }
        if (shuttingDown) {
            activeConnections.remove(instance.identityKey());
            closeQuietly(connection);
        }
    }

    private Mono<LettuceConnection> createCachedConnection(RedisInstanceProperties.Instance instance) {
        return Mono.fromCallable(() -> clientFactory.connect(instance))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnNext(connection -> registerConnection(instance, connection))
                .cache(
                        RedisConnectionManager::successTtl,
                        RedisConnectionManager::errorTtl,
                        RedisConnectionManager::emptyTtl);
    }

    static Duration successTtl(LettuceConnection connection) {
        return SUCCESS_CACHE_TTL;
    }

    static Duration errorTtl(Throwable error) {
        return FAILURE_RETRY_COOLDOWN;
    }

    static Duration emptyTtl() {
        return Duration.ZERO;
    }
}
