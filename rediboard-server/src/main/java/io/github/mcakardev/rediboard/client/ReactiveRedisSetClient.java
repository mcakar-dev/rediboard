package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.SetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.SetMembersWriteCommand;
import reactor.core.publisher.Mono;

public interface ReactiveRedisSetClient {

    Mono<RedisSetKeyDetail> getSetKey(ConnectionTarget target, KeyDetailQuery query);

    Mono<CollectionMutationResult> addMembers(ConnectionTarget target, SetMembersWriteCommand command);

    Mono<CollectionMutationResult> removeMember(ConnectionTarget target, SetMemberRemoveCommand command);
}
