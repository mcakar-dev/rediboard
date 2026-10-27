package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisStreamKeyDetail;
import io.github.mcakardev.rediboard.model.domain.StreamEntryCreatedResult;
import io.github.mcakardev.rediboard.model.domain.StreamEntryRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.StreamEntryWriteCommand;
import reactor.core.publisher.Mono;

public interface ReactiveRedisStreamClient {

    Mono<RedisStreamKeyDetail> getStreamKey(ConnectionTarget target, KeyDetailQuery query);

    Mono<StreamEntryCreatedResult> addEntry(ConnectionTarget target, StreamEntryWriteCommand command);

    Mono<CollectionMutationResult> deleteEntry(ConnectionTarget target, StreamEntryRemoveCommand command);
}
