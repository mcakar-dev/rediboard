package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ListElementRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementSetCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementsPushCommand;
import reactor.core.publisher.Mono;

public interface ListKeyService {

    Mono<CollectionMutationResult> pushElements(
            String instanceId, int database, ListElementsPushCommand command);

    Mono<CollectionMutationResult> setElementAtIndex(
            String instanceId, int database, ListElementSetCommand command);

    Mono<CollectionMutationResult> removeElements(
            String instanceId, int database, ListElementRemoveCommand command);
}
