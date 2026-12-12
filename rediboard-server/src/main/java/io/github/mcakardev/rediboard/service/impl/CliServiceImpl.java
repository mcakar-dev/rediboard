package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisCliClient;
import io.github.mcakardev.rediboard.model.domain.CliCommandCatalog;
import io.github.mcakardev.rediboard.model.domain.CliExecutionResult;
import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import io.github.mcakardev.rediboard.service.CliService;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.support.CliCommandSafetyGuard;
import io.github.mcakardev.rediboard.service.support.CliExecutionLimiter;
import io.github.mcakardev.rediboard.service.support.ReactiveServiceExecutor;
import io.github.mcakardev.rediboard.util.CliCommandTokenizer;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

@Service
@RequiredArgsConstructor
public class CliServiceImpl implements CliService {

    private static final Duration CLI_COMMAND_HARD_TIMEOUT = Duration.ofSeconds(30);

    private final InstanceService instanceService;
    private final ReactiveRedisCliClient cliClient;
    private final CliCommandSafetyGuard safetyGuard;
    private final CliExecutionLimiter executionLimiter;

    @Override
    public Mono<CliExecutionResult> executeCommand(
            String instanceId, int database, String rawCommand, boolean acknowledgeWarning) {
        return Mono.defer(() -> {
            safetyGuard.verifyCliEnabled();
            ConnectionTarget target = instanceService.resolveTarget(instanceId, database);
            ParsedCliCommand parsedCommand = CliCommandTokenizer.parse(rawCommand, acknowledgeWarning);
            safetyGuard.verifyStaticSafety(parsedCommand);
            executionLimiter.acquire(instanceId);

            AtomicBoolean commandDispatched = new AtomicBoolean(false);
            AtomicBoolean permitReleased = new AtomicBoolean(false);

            Mono<CliExecutionResult> operation = cliClient
                    .getReadOnlyCommands(target)
                    .flatMap(catalog -> executeValidatedCommand(
                            instanceId,
                            database,
                            target,
                            parsedCommand,
                            catalog,
                            commandDispatched,
                            permitReleased));

            return ReactiveServiceExecutor.executeWithTimeout(instanceId, operation)
                    .doFinally(signal -> {
                        if (!commandDispatched.get()) {
                            releasePermitOnce(instanceId, permitReleased);
                        }
                    });
        });
    }

    private Mono<CliExecutionResult> executeValidatedCommand(
            String instanceId,
            int database,
            ConnectionTarget target,
            ParsedCliCommand parsedCommand,
            CliCommandCatalog catalog,
            AtomicBoolean commandDispatched,
            AtomicBoolean permitReleased) {
        if (!safetyGuard.isReadOnlyCommand(parsedCommand, catalog.readOnlyCommands())) {
            instanceService.resolveWritableTarget(instanceId, database);
        }
        safetyGuard.verifyWarningAcknowledged(parsedCommand);
        long startNanos = System.nanoTime();
        Sinks.One<CliResultValue> completionSink = Sinks.one();
        try {
            Mono<CliResultValue> commandExecution = cliClient.executeCommand(target, parsedCommand);
            commandExecution
                    .timeout(CLI_COMMAND_HARD_TIMEOUT)
                    .defaultIfEmpty(CliResultValue.ofNil())
                    .subscribe(
                            resultValue -> completeDispatchedExecution(
                                    instanceId, permitReleased, completionSink, resultValue),
                            error -> failDispatchedExecution(
                                    instanceId, permitReleased, completionSink, error));
            commandDispatched.set(true);
        } catch (RuntimeException ex) {
            releasePermitOnce(instanceId, permitReleased);
            return Mono.error(ex);
        }
        return completionSink.asMono()
                .map(resultValue -> CliExecutionResult.builder()
                        .command(parsedCommand.rawCommand())
                        .executionTimeMs(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos))
                        .result(resultValue)
                        .metadataDegraded(catalog.degraded())
                        .build());
    }

    private void completeDispatchedExecution(
            String instanceId,
            AtomicBoolean permitReleased,
            Sinks.One<CliResultValue> completionSink,
            CliResultValue resultValue) {
        releasePermitOnce(instanceId, permitReleased);
        completionSink.tryEmitValue(resultValue);
    }

    private void failDispatchedExecution(
            String instanceId,
            AtomicBoolean permitReleased,
            Sinks.One<CliResultValue> completionSink,
            Throwable error) {
        releasePermitOnce(instanceId, permitReleased);
        completionSink.tryEmitError(error);
    }

    private void releasePermitOnce(String instanceId, AtomicBoolean permitReleased) {
        if (permitReleased.compareAndSet(false, true)) {
            executionLimiter.release(instanceId);
        }
    }
}
