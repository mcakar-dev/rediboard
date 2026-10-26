package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisSetClient;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.SetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.SetMembersWriteCommand;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.SetKeyService;
import io.github.mcakardev.rediboard.service.support.ReactiveServiceExecutor;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class SetKeyServiceImpl implements SetKeyService {

    private static final String COMMAND_NULL_MESSAGE = "command must not be null";

    private final InstanceService instanceService;
    private final ReactiveRedisSetClient setClient;

    @Override
    public Mono<CollectionMutationResult> addMembers(
            String instanceId, int database, SetMembersWriteCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, setClient.addMembers(target, command));
        });
    }

    @Override
    public Mono<CollectionMutationResult> removeMember(
            String instanceId, int database, SetMemberRemoveCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, setClient.removeMember(target, command));
        });
    }
}
