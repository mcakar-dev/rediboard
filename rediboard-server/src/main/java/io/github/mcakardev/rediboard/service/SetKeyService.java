package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.SetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.SetMembersWriteCommand;
import reactor.core.publisher.Mono;

public interface SetKeyService {

    Mono<CollectionMutationResult> addMembers(String instanceId, int database, SetMembersWriteCommand command);

    Mono<CollectionMutationResult> removeMember(String instanceId, int database, SetMemberRemoveCommand command);
}
