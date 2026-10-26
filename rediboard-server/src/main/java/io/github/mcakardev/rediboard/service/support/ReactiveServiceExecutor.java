package io.github.mcakardev.rediboard.service.support;

import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.RediBoardException;
import java.time.Duration;
import org.apache.commons.lang3.StringUtils;
import reactor.core.publisher.Mono;

public final class ReactiveServiceExecutor {

    private static final Duration KEY_OPERATION_TIMEOUT = Duration.ofSeconds(5);

    private ReactiveServiceExecutor() {
    }

    public static <T> Mono<T> executeWithTimeout(String instanceId, Mono<T> operation) {
        return operation
                .timeout(KEY_OPERATION_TIMEOUT)
                .onErrorMap(ex -> mapException(instanceId, ex));
    }

    private static Throwable mapException(String instanceId, Throwable ex) {
        if (ex instanceof RediBoardException || ex instanceof IllegalArgumentException) {
            return ex;
        }
        return new ConnectionException(instanceId, resolveErrorMessage(ex), ex);
    }

    private static String resolveErrorMessage(Throwable ex) {
        return StringUtils.isBlank(ex.getMessage()) ? ex.getClass().getSimpleName() : ex.getMessage();
    }
}
