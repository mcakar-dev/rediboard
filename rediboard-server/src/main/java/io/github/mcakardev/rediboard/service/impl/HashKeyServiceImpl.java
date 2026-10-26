package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisHashClient;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.HashFieldDeleteCommand;
import io.github.mcakardev.rediboard.model.domain.HashFieldWriteCommand;
import io.github.mcakardev.rediboard.service.HashKeyService;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.support.ReactiveServiceExecutor;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class HashKeyServiceImpl implements HashKeyService {

    private static final String COMMAND_NULL_MESSAGE = "command must not be null";

    private final InstanceService instanceService;
    private final ReactiveRedisHashClient hashClient;

    @Override
    public Mono<CollectionMutationResult> upsertField(
            String instanceId, int database, HashFieldWriteCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, hashClient.upsertField(target, command));
        });
    }

    @Override
    public Mono<CollectionMutationResult> deleteField(
            String instanceId, int database, HashFieldDeleteCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, hashClient.deleteField(target, command));
        });
    }
}
