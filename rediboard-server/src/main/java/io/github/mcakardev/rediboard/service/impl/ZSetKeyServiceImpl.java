package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisZSetClient;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberWriteCommand;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.ZSetKeyService;
import io.github.mcakardev.rediboard.service.support.ReactiveServiceExecutor;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class ZSetKeyServiceImpl implements ZSetKeyService {

    private static final String COMMAND_NULL_MESSAGE = "command must not be null";

    private final InstanceService instanceService;
    private final ReactiveRedisZSetClient zSetClient;

    @Override
    public Mono<CollectionMutationResult> upsertMember(
            String instanceId, int database, ZSetMemberWriteCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, zSetClient.upsertMember(target, command));
        });
    }

    @Override
    public Mono<CollectionMutationResult> removeMember(
            String instanceId, int database, ZSetMemberRemoveCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, zSetClient.removeMember(target, command));
        });
    }
}
