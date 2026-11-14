package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisCliClient;
import io.github.mcakardev.rediboard.model.domain.CliExecutionResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import io.github.mcakardev.rediboard.service.CliService;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.support.CliCommandSafetyGuard;
import io.github.mcakardev.rediboard.service.support.ReactiveServiceExecutor;
import io.github.mcakardev.rediboard.util.CliCommandTokenizer;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class CliServiceImpl implements CliService {

    private final InstanceService instanceService;
    private final ReactiveRedisCliClient cliClient;
    private final CliCommandSafetyGuard safetyGuard;

    @Override
    public Mono<CliExecutionResult> executeCommand(
            String instanceId, int database, String rawCommand, boolean acknowledgeWarning) {
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveTarget(instanceId, database);
            ParsedCliCommand parsedCommand = CliCommandTokenizer.parse(rawCommand, acknowledgeWarning);
            safetyGuard.verifyStaticSafety(parsedCommand);

            Mono<CliExecutionResult> operation = cliClient
                    .getReadOnlyCommands(target)
                    .flatMap(readOnlyCommands -> {
                        if (!safetyGuard.isReadOnlyCommand(parsedCommand, readOnlyCommands)) {
                            instanceService.resolveWritableTarget(instanceId, database);
                        }
                        safetyGuard.verifyWarningAcknowledged(parsedCommand);
                        long startNanos = System.nanoTime();
                        return cliClient
                                .executeCommand(target, parsedCommand)
                                .map(resultValue -> CliExecutionResult.builder()
                                        .command(parsedCommand.rawCommand())
                                        .executionTimeMs(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos))
                                        .result(resultValue)
                                        .build());
                    });
            return ReactiveServiceExecutor.executeWithTimeout(instanceId, operation);
        });
    }
}
