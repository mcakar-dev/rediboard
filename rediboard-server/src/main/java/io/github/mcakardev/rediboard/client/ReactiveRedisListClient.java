package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.ListElementRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementSetCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementsPushCommand;
import io.github.mcakardev.rediboard.model.domain.RedisListKeyDetail;
import reactor.core.publisher.Mono;

public interface ReactiveRedisListClient {

    Mono<RedisListKeyDetail> getListKey(ConnectionTarget target, KeyDetailQuery query);

    Mono<CollectionMutationResult> pushElements(ConnectionTarget target, ListElementsPushCommand command);

    Mono<CollectionMutationResult> setElementAtIndex(ConnectionTarget target, ListElementSetCommand command);

    Mono<CollectionMutationResult> removeElements(ConnectionTarget target, ListElementRemoveCommand command);
}
