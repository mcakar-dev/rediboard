package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisCliClient;
import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.exception.DangerousCommandException;
import io.github.mcakardev.rediboard.exception.ReadOnlyInstanceException;
import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.support.CliCommandSafetyGuard;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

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

    private CliServiceImpl cliService;

    @BeforeEach
    void setUp() {
        CliCommandSafetyGuard safetyGuard =
                new CliCommandSafetyGuard(new CliSafetyProperties(false, Set.of()));
        cliService = new CliServiceImpl(instanceService, cliClient, safetyGuard);
    }

    @Test
    void givenWritableAndReadOnlyTargets_whenExecuteCommand_thenEnforcesSafetyAndReturnsExecutionResult() {
        Mockito.doReturn(TARGET).when(instanceService).resolveTarget(INSTANCE_ID, DATABASE_INDEX);
        Mockito.doReturn(Mono.just(Set.of("PING", "GET")))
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
}
