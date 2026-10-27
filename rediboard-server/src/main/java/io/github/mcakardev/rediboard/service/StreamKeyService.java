package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.StreamEntryCreatedResult;
import io.github.mcakardev.rediboard.model.domain.StreamEntryRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.StreamEntryWriteCommand;
import reactor.core.publisher.Mono;

public interface StreamKeyService {

    Mono<StreamEntryCreatedResult> addEntry(
            String instanceId, int database, StreamEntryWriteCommand command);

    Mono<CollectionMutationResult> deleteEntry(
            String instanceId, int database, StreamEntryRemoveCommand command);
}
