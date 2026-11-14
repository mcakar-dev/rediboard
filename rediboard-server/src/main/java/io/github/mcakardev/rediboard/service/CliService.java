package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.CliExecutionResult;
import reactor.core.publisher.Mono;

public interface CliService {

    Mono<CliExecutionResult> executeCommand(
            String instanceId, int database, String rawCommand, boolean acknowledgeWarning);
}
