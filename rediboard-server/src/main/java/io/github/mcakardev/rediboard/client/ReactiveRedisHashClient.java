package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.HashFieldDeleteCommand;
import io.github.mcakardev.rediboard.model.domain.HashFieldWriteCommand;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisHashKeyDetail;
import reactor.core.publisher.Mono;

public interface ReactiveRedisHashClient {

    Mono<RedisHashKeyDetail> getHashKey(ConnectionTarget target, KeyDetailQuery query);

    Mono<CollectionMutationResult> upsertField(ConnectionTarget target, HashFieldWriteCommand command);

    Mono<CollectionMutationResult> deleteField(ConnectionTarget target, HashFieldDeleteCommand command);
}
