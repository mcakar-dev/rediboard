package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationCommand;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.domain.StringKeyWriteCommand;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import reactor.core.publisher.Mono;

public interface ReactiveRedisKeyClient {

    Mono<KeyScanPage> scanKeys(ConnectionTarget target, KeyScanQuery query);

    Mono<RedisDataType> resolveKeyType(ConnectionTarget target, String key);

    Mono<RedisStringKeyDetail> getStringKey(ConnectionTarget target, String key, boolean force);

    Mono<RedisStringKeyDetail> setStringKey(ConnectionTarget target, StringKeyWriteCommand command);

    Mono<RedisStringKeyDetail> updateStringKey(ConnectionTarget target, StringKeyWriteCommand command);

    Mono<Boolean> deleteKey(ConnectionTarget target, String key);

    Mono<BulkKeyOperationResult> executeBulkOperation(ConnectionTarget target, BulkKeyOperationCommand command);
}
