package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.lettuce.core.RedisCommandTimeoutException;
import io.lettuce.core.RedisConnectionException;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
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

    private static final String CLI_CONNECTION_SCOPE = "cli:";
    private static final String SHUTDOWN_MESSAGE = "RedisConnectionManager is shutting down";
    private static final long CACHE_TTL_DAYS = 36_500L;
    static final Duration SUCCESS_CACHE_TTL = Duration.ofDays(CACHE_TTL_DAYS);
    static final Duration FAILURE_RETRY_COOLDOWN = Duration.ofSeconds(5);
    static final Duration STATUS_CHECK_TIMEOUT = Duration.ofSeconds(2);
    static final Duration STATUS_CACHE_TTL = Duration.ofSeconds(5);

    private final RedisClientFactory clientFactory;
    private final Map<String, Mono<LettuceConnection>> connections = new ConcurrentHashMap<>();
    private final Map<String, LettuceConnection> activeConnections = new ConcurrentHashMap<>();
    private final Map<String, Mono<ConnectionStatus>> statusCache = new ConcurrentHashMap<>();
    private final Object lifecycleLock = new Object();
    private volatile boolean shuttingDown;

    public Mono<RedisReactiveCommands<String, String>> getConnection(ConnectionTarget target) {
        return getScopedConnection(target.connectionPoolKey(), target);
    }

    public Mono<RedisReactiveCommands<String, String>> getCliConnection(ConnectionTarget target) {
        return getScopedConnection(CLI_CONNECTION_SCOPE + target.connectionPoolKey(), target);
    }

    private Mono<RedisReactiveCommands<String, String>> getScopedConnection(
            String connectionKey, ConnectionTarget target) {
        return Mono.defer(() -> {
            if (shuttingDown) {
                return Mono.error(new IllegalStateException(SHUTDOWN_MESSAGE));
            }
            Mono<LettuceConnection> cached =
                    connections.computeIfAbsent(connectionKey, key -> createCachedConnection(key, target));
            return cached.flatMap(
                    lettuceConnection -> resolveLiveCommands(connectionKey, target, cached, lettuceConnection));
        });
    }

    private Mono<RedisReactiveCommands<String, String>> resolveLiveCommands(
            String connectionKey,
            ConnectionTarget target,
            Mono<LettuceConnection> cached,
            LettuceConnection lettuceConnection) {
        if (shuttingDown) {
            closeQuietly(lettuceConnection);
            return Mono.error(new IllegalStateException(SHUTDOWN_MESSAGE));
        }
        if (lettuceConnection.isOpen()) {
            return Mono.just(lettuceConnection.connection().reactive());
        }
        evictConnection(connectionKey, cached, lettuceConnection);
        if (shuttingDown) {
            return Mono.error(new IllegalStateException(SHUTDOWN_MESSAGE));
        }
        Mono<LettuceConnection> refreshed =
                connections.computeIfAbsent(connectionKey, key -> createCachedConnection(key, target));
        return refreshed.flatMap(this::extractActiveCommands);
    }

    private void evictConnection(
            String connectionKey,
            Mono<LettuceConnection> cached,
            LettuceConnection lettuceConnection) {
        connections.remove(connectionKey, cached);
        synchronized (lifecycleLock) {
            activeConnections.remove(connectionKey, lettuceConnection);
        }
        closeQuietly(lettuceConnection);
    }

    private Mono<RedisReactiveCommands<String, String>> extractActiveCommands(
            LettuceConnection lettuceConnection) {
        if (shuttingDown) {
            closeQuietly(lettuceConnection);
            return Mono.error(new IllegalStateException(SHUTDOWN_MESSAGE));
        }
        return Mono.just(lettuceConnection.connection().reactive());
    }

    public Mono<RedisReactiveCommands<String, String>> getConnection(ConnectionTarget target, int database) {
        return Mono.defer(() -> getConnection(target.withDatabase(database)));
    }

    public Mono<ConnectionStatus> checkStatus(ConnectionTarget target) {
        if (shuttingDown) {
            return Mono.just(ConnectionStatus.DISCONNECTED);
        }
        return statusCache.computeIfAbsent(
                target.connectionPoolKey(),
                key -> fetchStatus(target).cache(STATUS_CACHE_TTL));
    }

    private Mono<ConnectionStatus> fetchStatus(ConnectionTarget target) {
        return getConnection(target)
                .flatMap(RedisReactiveCommands::ping)
                .timeout(STATUS_CHECK_TIMEOUT)
                .map(pong -> ConnectionStatus.CONNECTED)
                .onErrorResume(TimeoutException.class, ex -> {
                    log.debug("Status check timed out for Redis instance {}", target.name());
                    return Mono.just(ConnectionStatus.DISCONNECTED);
                })
                .onErrorResume(RedisCommandTimeoutException.class, ex -> {
                    log.debug("Redis command timed out for instance {}", target.name());
                    return Mono.just(ConnectionStatus.DISCONNECTED);
                })
                .onErrorResume(RedisConnectionException.class, ex -> {
                    log.debug("Redis instance {} is disconnected: {}", target.name(), ex.getMessage());
                    return Mono.just(ConnectionStatus.DISCONNECTED);
                })
                .onErrorResume(RuntimeException.class, ex -> {
                    log.warn("Unexpected error checking status for Redis instance {}: {}", target.name(), ex.getMessage());
                    return Mono.just(ConnectionStatus.ERROR);
                });
    }

    @PreDestroy
    public void shutdown() {
        List<LettuceConnection> toClose;
        synchronized (lifecycleLock) {
            shuttingDown = true;
            statusCache.clear();
            toClose = List.copyOf(activeConnections.values());
            activeConnections.clear();
            connections.clear();
        }
        toClose.forEach(this::closeQuietly);
    }

    private void closeQuietly(LettuceConnection lettuceConnection) {
        try {
            lettuceConnection.closeAsync().whenComplete((ignored, error) -> {
                if (error != null) {
                    log.error("Failed to close Redis connection asynchronously", error);
                }
            });
        } catch (RuntimeException ex) {
            log.error("Failed to close Redis connection during shutdown", ex);
        }
    }

    void registerConnection(String connectionKey, LettuceConnection connection) {
        LettuceConnection previous = null;
        boolean closeIncoming = false;
        synchronized (lifecycleLock) {
            if (shuttingDown) {
                closeIncoming = true;
            } else {
                previous = activeConnections.put(connectionKey, connection);
            }
        }
        if (previous != null) {
            closeQuietly(previous);
        }
        if (closeIncoming) {
            closeQuietly(connection);
        }
    }

    private Mono<LettuceConnection> createCachedConnection(String connectionKey, ConnectionTarget target) {
        return Mono.fromCallable(() -> clientFactory.connect(target))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnNext(connection -> registerConnection(connectionKey, connection))
                .cache(
                        RedisConnectionManager::successTtl,
                        RedisConnectionManager::errorTtl,
                        RedisConnectionManager::emptyTtl);
    }

    private static Duration successTtl(LettuceConnection connection) {
        return SUCCESS_CACHE_TTL;
    }

    private static Duration errorTtl(Throwable error) {
        return FAILURE_RETRY_COOLDOWN;
    }

    private static Duration emptyTtl() {
        return Duration.ZERO;
    }
}
