package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisZSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberWriteCommand;
import reactor.core.publisher.Mono;

public interface ReactiveRedisZSetClient {

    Mono<RedisZSetKeyDetail> getZSetKey(ConnectionTarget target, KeyDetailQuery query);

    Mono<CollectionMutationResult> upsertMember(ConnectionTarget target, ZSetMemberWriteCommand command);

    Mono<CollectionMutationResult> removeMember(ConnectionTarget target, ZSetMemberRemoveCommand command);
}
