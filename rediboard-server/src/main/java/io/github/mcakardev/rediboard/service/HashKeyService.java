package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.HashFieldDeleteCommand;
import io.github.mcakardev.rediboard.model.domain.HashFieldWriteCommand;
import reactor.core.publisher.Mono;

public interface HashKeyService {

    Mono<CollectionMutationResult> upsertField(String instanceId, int database, HashFieldWriteCommand command);

    Mono<CollectionMutationResult> deleteField(String instanceId, int database, HashFieldDeleteCommand command);
}
