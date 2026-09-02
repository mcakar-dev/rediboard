package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisConnectionManager {

    static final Duration SUCCESS_CACHE_TTL = Duration.ofDays(365L * 100);
    static final Duration FAILURE_RETRY_COOLDOWN = Duration.ofSeconds(5);

    private final RedisClientFactory clientFactory;
    private final Map<String, Mono<LettuceConnection>> connections = new ConcurrentHashMap<>();

    public Mono<RedisReactiveCommands<String, String>> getConnection(RedisInstanceProperties.Instance instance) {
        return connections
                .computeIfAbsent(instance.identityKey(), key -> createCachedConnection(instance))
                .map(lettuceConnection -> lettuceConnection.connection().reactive());
    }

    public Mono<ConnectionStatus> checkStatus(RedisInstanceProperties.Instance instance) {
        return getConnection(instance)
                .flatMap(RedisReactiveCommands::ping)
                .map(pong -> ConnectionStatus.CONNECTED)
                .onErrorResume(ex -> Mono.just(ConnectionStatus.ERROR));
    }

    @PreDestroy
    public void shutdown() {
        connections
                .values()
                .forEach(mono -> mono.doOnNext(LettuceConnection::close)
                        .doOnError(ex -> log.error("Failed to close Redis connection during shutdown", ex))
                        .onErrorResume(ex -> Mono.empty())
                        .block());
    }

    private Mono<LettuceConnection> createCachedConnection(RedisInstanceProperties.Instance instance) {
        return Mono.fromCallable(() -> clientFactory.connect(instance))
                .subscribeOn(Schedulers.boundedElastic())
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
