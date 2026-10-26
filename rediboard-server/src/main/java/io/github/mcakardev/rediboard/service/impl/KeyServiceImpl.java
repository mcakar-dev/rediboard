package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisKeyClient;
import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationCommand;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.domain.StringKeyWriteCommand;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.KeyService;
import io.github.mcakardev.rediboard.service.strategy.KeyDetailReaderStrategy;
import io.github.mcakardev.rediboard.service.support.ReactiveServiceExecutor;
import java.util.List;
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
    private static final String UNSUPPORTED_DETAIL_TYPE_TEMPLATE =
            "Key '%s' is of type '%s'; detail view is not supported for this type";

    private final InstanceService instanceService;
    private final ReactiveRedisKeyClient keyClient;
    private final List<KeyDetailReaderStrategy> detailStrategies;

    @Override
    public Mono<KeyScanPage> scanKeys(String instanceId, int database, KeyScanQuery query) {
        Objects.requireNonNull(query, QUERY_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, keyClient.scanKeys(target, query));
        });
    }

    @Override
    public Mono<RedisKeyDetail> getKeyDetail(String instanceId, int database, KeyDetailQuery query) {
        Objects.requireNonNull(query, QUERY_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveTarget(instanceId, database);
            Mono<RedisKeyDetail> operation = keyClient
                    .resolveKeyType(target, query.key())
                    .flatMap(dataType -> dispatchStrategy(target, query, dataType));
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, operation);
        });
    }

    @Override
    public Mono<RedisStringKeyDetail> createStringKey(
            String instanceId, int database, StringKeyWriteCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, keyClient.setStringKey(target, command));
        });
    }

    @Override
    public Mono<RedisStringKeyDetail> updateStringKey(
            String instanceId, int database, StringKeyWriteCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(
                    instanceId, keyClient.updateStringKey(target, command));
        });
    }

    @Override
    public Mono<Void> deleteKey(String instanceId, int database, String key) {
        validateKeyName(key);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, keyClient.deleteKey(target, key))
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
            return ReactiveServiceExecutor.executeWithTimeout(
                    instanceId, keyClient.executeBulkOperation(target, command));
        });
    }

    private Mono<RedisKeyDetail> dispatchStrategy(
            ConnectionTarget target, KeyDetailQuery query, RedisDataType dataType) {
        for (KeyDetailReaderStrategy strategy : detailStrategies) {
            if (strategy.supportedType() == dataType) {
                return strategy.readDetail(target, query).map(detail -> detail);
            }
        }
        return Mono.error(new IllegalArgumentException(
                UNSUPPORTED_DETAIL_TYPE_TEMPLATE.formatted(query.key(), dataType.value())));
    }

    private static void validateKeyName(String key) {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(KEY_BLANK_MESSAGE);
        }
    }
}
