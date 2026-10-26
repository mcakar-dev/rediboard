package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisKeyClient;
import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.exception.RediBoardException;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationCommand;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.domain.StringKeyWriteCommand;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.KeyService;
import java.time.Duration;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class KeyServiceImpl implements KeyService {

    private static final String QUERY_NULL_MESSAGE = "query must not be null";
    private static final String COMMAND_NULL_MESSAGE = "command must not be null";
    private static final String KEY_BLANK_MESSAGE = "Key name must not be blank";
    private static final Duration KEY_OPERATION_TIMEOUT = Duration.ofSeconds(5);

    private final InstanceService instanceService;
    private final ReactiveRedisKeyClient keyClient;

    @Override
    public Mono<KeyScanPage> scanKeys(String instanceId, int database, KeyScanQuery query) {
        Objects.requireNonNull(query, QUERY_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveTarget(instanceId, database);
            return executeWithTimeout(instanceId, keyClient.scanKeys(target, query));
        });
    }

    @Override
    public Mono<RedisStringKeyDetail> getStringKey(String instanceId, int database, String key, boolean force) {
        validateKeyName(key);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveTarget(instanceId, database);
            return executeWithTimeout(instanceId, keyClient.getStringKey(target, key, force));
        });
    }

    @Override
    public Mono<RedisStringKeyDetail> createStringKey(
            String instanceId, int database, StringKeyWriteCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return executeWithTimeout(instanceId, keyClient.setStringKey(target, command));
        });
    }

    @Override
    public Mono<RedisStringKeyDetail> updateStringKey(
            String instanceId, int database, StringKeyWriteCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return executeWithTimeout(instanceId, keyClient.updateStringKey(target, command));
        });
    }

    @Override
    public Mono<Void> deleteKey(String instanceId, int database, String key) {
        validateKeyName(key);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return executeWithTimeout(instanceId, keyClient.deleteKey(target, key))
                    .flatMap(deleted -> Boolean.TRUE.equals(deleted)
                            ? Mono.empty()
                            : Mono.error(new KeyNotFoundException(key)));
        });
    }

    @Override
    public Mono<BulkKeyOperationResult> executeBulkOperation(
            String instanceId, int database, BulkKeyOperationCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return executeWithTimeout(instanceId, keyClient.executeBulkOperation(target, command));
        });
    }

    private static void validateKeyName(String key) {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(KEY_BLANK_MESSAGE);
        }
    }

    private static <T> Mono<T> executeWithTimeout(String instanceId, Mono<T> operation) {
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
