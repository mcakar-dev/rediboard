package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisStreamClient;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.StreamEntryCreatedResult;
import io.github.mcakardev.rediboard.model.domain.StreamEntryRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.StreamEntryWriteCommand;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.StreamKeyService;
import io.github.mcakardev.rediboard.service.support.ReactiveServiceExecutor;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class StreamKeyServiceImpl implements StreamKeyService {

    private static final String COMMAND_NULL_MESSAGE = "command must not be null";

    private final InstanceService instanceService;
    private final ReactiveRedisStreamClient streamClient;

    @Override
    public Mono<StreamEntryCreatedResult> addEntry(
            String instanceId, int database, StreamEntryWriteCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, streamClient.addEntry(target, command));
        });
    }

    @Override
    public Mono<CollectionMutationResult> deleteEntry(
            String instanceId, int database, StreamEntryRemoveCommand command) {
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveWritableTarget(instanceId, database);
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, streamClient.deleteEntry(target, command));
        });
    }
}
