package io.github.mcakardev.rediboard.service.support;

import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.RediBoardException;
import io.lettuce.core.RedisCommandTimeoutException;
import java.time.Duration;
import java.util.concurrent.TimeoutException;
import reactor.core.publisher.Mono;

public final class ReactiveServiceExecutor {

    private static final Duration KEY_OPERATION_TIMEOUT = Duration.ofSeconds(5);
    public static final String TIMEOUT_REASON = "Operation timed out";
    public static final String CONNECTION_UNAVAILABLE_REASON = "Redis connection unavailable";

    private ReactiveServiceExecutor() {
    }

    public static <T> Mono<T> executeWithTimeout(String instanceId, Mono<T> operation) {
        return operation
                .timeout(KEY_OPERATION_TIMEOUT)
                .onErrorMap(ex -> mapException(instanceId, ex));
    }

    public static String resolveSafeConnectionReason(Throwable ex) {
        if (ex instanceof TimeoutException || ex instanceof RedisCommandTimeoutException) {
            return TIMEOUT_REASON;
        }
        return CONNECTION_UNAVAILABLE_REASON;
    }

    private static Throwable mapException(String instanceId, Throwable ex) {
        if (ex instanceof RediBoardException || ex instanceof IllegalArgumentException) {
            return ex;
        }
        return new ConnectionException(instanceId, resolveSafeConnectionReason(ex), ex);
    }
}
