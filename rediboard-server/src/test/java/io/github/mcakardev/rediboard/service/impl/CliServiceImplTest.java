package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisCliClient;
import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.exception.CliDisabledException;
import io.github.mcakardev.rediboard.exception.CliRateLimitException;
import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.DangerousCommandException;
import io.github.mcakardev.rediboard.exception.ReadOnlyInstanceException;
import io.github.mcakardev.rediboard.model.domain.CliCommandCatalog;
import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.support.CliCommandSafetyGuard;
import io.github.mcakardev.rediboard.service.support.CliExecutionLimiter;
import java.time.Duration;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;
import reactor.test.scheduler.VirtualTimeScheduler;

@ExtendWith(MockitoExtension.class)
class CliServiceImplTest {

    private static final String INSTANCE_ID = "local-redis";
    private static final int DATABASE_INDEX = 0;
    private static final ConnectionTarget TARGET =
            new ConnectionTarget("Local Redis", "localhost", 6379, "", "", DATABASE_INDEX, false);

    @Mock
    private InstanceService instanceService;

    @Mock
    private ReactiveRedisCliClient cliClient;

    private CliCommandSafetyGuard safetyGuard;
    private CliExecutionLimiter executionLimiter;
    private CliServiceImpl cliService;

    @BeforeEach
    void setUp() {
        CliSafetyProperties properties = createProperties(
                CliSafetyProperties.DEFAULT_ENABLED, CliSafetyProperties.DEFAULT_MAX_CONCURRENT);
        safetyGuard = new CliCommandSafetyGuard(properties);
        executionLimiter = new CliExecutionLimiter(properties);
        cliService = new CliServiceImpl(
                instanceService, cliClient, safetyGuard, executionLimiter);
    }

    @Test
    void givenWritableAndReadOnlyTargets_whenExecuteCommand_thenEnforcesSafetyAndReturnsExecutionResult() {
        Mockito.doReturn(TARGET).when(instanceService).resolveTarget(INSTANCE_ID, DATABASE_INDEX);
        Mockito.doReturn(Mono.just(new CliCommandCatalog(Set.of("PING", "GET"), false)))
                .when(cliClient)
                .getReadOnlyCommands(TARGET);
        Mockito.doReturn(Mono.just(CliResultValue.ofStatus("PONG")), Mono.just(CliResultValue.ofStatus("OK")))
                .when(cliClient)
                .executeCommand(Mockito.eq(TARGET), Mockito.any(ParsedCliCommand.class));
        Mockito.doReturn(TARGET)
                .doThrow(new ReadOnlyInstanceException(INSTANCE_ID))
                .when(instanceService)
                .resolveWritableTarget(INSTANCE_ID, DATABASE_INDEX);

        StepVerifier.create(cliService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "PING", false))
                .assertNext(result -> {
                    Assertions.assertThat(result.command()).isEqualTo("PING");
                    Assertions.assertThat(result.executionTimeMs()).isGreaterThanOrEqualTo(0L);
                    Assertions.assertThat(result.result()).isEqualTo(CliResultValue.ofStatus("PONG"));
                })
                .verifyComplete();

        StepVerifier.create(cliService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "SET k v", false))
                .assertNext(result -> Assertions.assertThat(result.result()).isEqualTo(CliResultValue.ofStatus("OK")))
                .verifyComplete();

        StepVerifier.create(cliService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "SET k v", false))
                .expectError(ReadOnlyInstanceException.class)
                .verify();

        StepVerifier.create(cliService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "FLUSHALL", false))
                .expectError(DangerousCommandException.class)
                .verify();
    }

    @Test
    void givenSlowRedisCommandTimingOut_whenTimeoutTriggers_thenPermitRemainsHeldUntilRedisCompletes() {
        CliExecutionLimiter singlePermitLimiter =
                new CliExecutionLimiter(createProperties(CliSafetyProperties.DEFAULT_ENABLED, 1));
        CliServiceImpl limitedService = new CliServiceImpl(
                instanceService, cliClient, safetyGuard, singlePermitLimiter);
        Sinks.One<CliResultValue> slowReply = Sinks.one();

        Mockito.doReturn(TARGET).when(instanceService).resolveTarget(INSTANCE_ID, DATABASE_INDEX);
        Mockito.doReturn(Mono.just(new CliCommandCatalog(Set.of("SORT"), false)))
                .when(cliClient)
                .getReadOnlyCommands(TARGET);
        Mockito.doReturn(slowReply.asMono())
                .doReturn(Mono.just(CliResultValue.ofStatus("OK")))
                .when(cliClient)
                .executeCommand(Mockito.eq(TARGET), Mockito.any(ParsedCliCommand.class));

        StepVerifier.withVirtualTime(() ->
                        limitedService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "SORT mylist", true))
                .thenAwait(Duration.ofSeconds(5))
                .expectError(ConnectionException.class)
                .verify();

        StepVerifier.create(limitedService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "SORT mylist", true))
                .expectError(CliRateLimitException.class)
                .verify();

        slowReply.tryEmitValue(CliResultValue.ofStatus("DONE"));

        StepVerifier.create(limitedService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "SORT mylist", true))
                .assertNext(result -> Assertions.assertThat(result.result()).isEqualTo(CliResultValue.ofStatus("OK")))
                .verifyComplete();

        Sinks.One<CliResultValue> failingExecution = Sinks.one();
        Mockito.doReturn(failingExecution.asMono())
                .when(cliClient)
                .executeCommand(Mockito.eq(TARGET), Mockito.any(ParsedCliCommand.class));

        StepVerifier.withVirtualTime(() ->
                        limitedService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "SORT mylist", true))
                .thenAwait(Duration.ofSeconds(5))
                .expectError(ConnectionException.class)
                .verify();

        StepVerifier.create(limitedService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "SORT mylist", true))
                .expectError(CliRateLimitException.class)
                .verify();

        failingExecution.tryEmitError(
                new ConnectionException(INSTANCE_ID, "Redis failure", new RuntimeException("boom")));

        Sinks.One<CliCommandCatalog> delayedCatalog = Sinks.one();
        Mockito.doReturn(delayedCatalog.asMono()).when(cliClient).getReadOnlyCommands(TARGET);

        StepVerifier.create(limitedService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "PING", false))
                .thenCancel()
                .verify();

        singlePermitLimiter.acquire(INSTANCE_ID);
        singlePermitLimiter.release(INSTANCE_ID);
    }

    @Test
    void givenHungRedisCommand_whenHardTimeoutElapses_thenReleasesConcurrencyPermit() {
        CliExecutionLimiter singlePermitLimiter =
                new CliExecutionLimiter(createProperties(CliSafetyProperties.DEFAULT_ENABLED, 1));
        CliServiceImpl limitedService = new CliServiceImpl(
                instanceService, cliClient, safetyGuard, singlePermitLimiter);
        Sinks.One<CliResultValue> hungReply = Sinks.one();

        Mockito.doReturn(TARGET).when(instanceService).resolveTarget(INSTANCE_ID, DATABASE_INDEX);
        Mockito.doReturn(Mono.just(new CliCommandCatalog(Set.of("SORT"), false)))
                .when(cliClient)
                .getReadOnlyCommands(TARGET);
        Mockito.doReturn(hungReply.asMono())
                .when(cliClient)
                .executeCommand(Mockito.eq(TARGET), Mockito.any(ParsedCliCommand.class));

        VirtualTimeScheduler scheduler = VirtualTimeScheduler.getOrSet();
        try {
            StepVerifier.create(limitedService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "SORT mylist", true))
                    .then(() -> scheduler.advanceTimeBy(Duration.ofSeconds(5)))
                    .expectError(ConnectionException.class)
                    .verify();

            StepVerifier.create(limitedService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "SORT mylist", true))
                    .expectError(CliRateLimitException.class)
                    .verify();

            scheduler.advanceTimeBy(Duration.ofSeconds(25));

            singlePermitLimiter.acquire(INSTANCE_ID);
            singlePermitLimiter.release(INSTANCE_ID);
        } finally {
            VirtualTimeScheduler.reset();
        }
    }

    @Test
    void givenDisabledCli_whenExecuteCommand_thenThrowsCliDisabledExceptionWithoutDispatching() {
        CliCommandSafetyGuard disabledGuard =
                new CliCommandSafetyGuard(createProperties(false, CliSafetyProperties.DEFAULT_MAX_CONCURRENT));
        CliServiceImpl disabledService = new CliServiceImpl(
                instanceService, cliClient, disabledGuard, executionLimiter);

        StepVerifier.create(disabledService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "PING", false))
                .expectError(CliDisabledException.class)
                .verify();

        Mockito.verifyNoInteractions(instanceService, cliClient);
    }

    @Test
    void givenCliClientThrowsSynchronouslyOnDispatch_whenExecuteCommand_thenReleasesPermitImmediately() {
        CliExecutionLimiter singlePermitLimiter =
                new CliExecutionLimiter(createProperties(CliSafetyProperties.DEFAULT_ENABLED, 1));
        CliServiceImpl limitedService = new CliServiceImpl(
                instanceService, cliClient, safetyGuard, singlePermitLimiter);

        Mockito.doReturn(TARGET).when(instanceService).resolveTarget(INSTANCE_ID, DATABASE_INDEX);
        Mockito.doReturn(Mono.just(new CliCommandCatalog(Set.of("PING"), false)))
                .when(cliClient)
                .getReadOnlyCommands(TARGET);
        Mockito.doThrow(new IllegalStateException("Dispatch failed synchronously"))
                .when(cliClient)
                .executeCommand(Mockito.eq(TARGET), Mockito.any(ParsedCliCommand.class));

        StepVerifier.create(limitedService.executeCommand(INSTANCE_ID, DATABASE_INDEX, "PING", false))
                .expectError(ConnectionException.class)
                .verify();

        singlePermitLimiter.acquire(INSTANCE_ID);
        singlePermitLimiter.release(INSTANCE_ID);
    }

    private static CliSafetyProperties createProperties(boolean cliEnabled, int maxConcurrent) {
        return new CliSafetyProperties(
                cliEnabled,
                false,
                Set.of(),
                maxConcurrent,
                CliSafetyProperties.DEFAULT_MAX_REQUESTS_PER_WINDOW,
                CliSafetyProperties.DEFAULT_RATE_WINDOW);
    }
}
