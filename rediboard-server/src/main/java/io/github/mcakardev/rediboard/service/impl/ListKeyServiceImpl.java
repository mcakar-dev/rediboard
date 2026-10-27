package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisListClient;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ListElementRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementSetCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementsPushCommand;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.ListKeyService;
import io.github.mcakardev.rediboard.service.support.ReactiveServiceExecutor;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class ListKeyServiceImpl implements ListKeyService {

    private static final String COMMAND_NULL_MESSAGE = "command must not be null";

    private final InstanceService instanceService;
    private final ReactiveRedisListClient listClient;

    @Override
    public Mono<CollectionMutationResult> pushElements(
            String instanceId, int database, ListElementsPushCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, listClient.pushElements(target, command));
        });
    }

    @Override
    public Mono<CollectionMutationResult> setElementAtIndex(
            String instanceId, int database, ListElementSetCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(
                    instanceId, listClient.setElementAtIndex(target, command));
        });
    }

    @Override
    public Mono<CollectionMutationResult> removeElements(
            String instanceId, int database, ListElementRemoveCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, listClient.removeElements(target, command));
        });
    }
}
