package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationCommand;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.domain.StringKeyWriteCommand;
import reactor.core.publisher.Mono;

public interface KeyService {

    Mono<KeyScanPage> scanKeys(String instanceId, int database, KeyScanQuery query);

    Mono<RedisKeyDetail> getKeyDetail(String instanceId, int database, KeyDetailQuery query);

    Mono<RedisStringKeyDetail> createStringKey(String instanceId, int database, StringKeyWriteCommand command);

    Mono<RedisStringKeyDetail> updateStringKey(String instanceId, int database, StringKeyWriteCommand command);

    Mono<Void> deleteKey(String instanceId, int database, String key);

    Mono<BulkKeyOperationResult> executeBulkOperation(
            String instanceId, int database, BulkKeyOperationCommand command);
}
