package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberWriteCommand;
import reactor.core.publisher.Mono;

public interface ZSetKeyService {

    Mono<CollectionMutationResult> upsertMember(
            String instanceId, int database, ZSetMemberWriteCommand command);

    Mono<CollectionMutationResult> removeMember(
            String instanceId, int database, ZSetMemberRemoveCommand command);
}
