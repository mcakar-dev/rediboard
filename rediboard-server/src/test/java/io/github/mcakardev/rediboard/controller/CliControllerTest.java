package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.exception.CliDisabledException;
import io.github.mcakardev.rediboard.exception.DangerousCommandException;
import io.github.mcakardev.rediboard.exception.GlobalExceptionHandler;
import io.github.mcakardev.rediboard.mapper.CliMapperImpl;
import io.github.mcakardev.rediboard.model.domain.CliExecutionResult;
import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.dto.request.CliCommandRequest;
import io.github.mcakardev.rediboard.model.enums.CliCommandRisk;
import io.github.mcakardev.rediboard.service.CliService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(controllers = CliController.class)
@Import({CliMapperImpl.class, GlobalExceptionHandler.class})
class CliControllerTest {

    private static final String INSTANCE_ID = "local-redis";
    private static final int DATABASE_INDEX = 0;
    private static final String CLI_URI = "/api/instances/local-redis/databases/0/cli";

    @Autowired
    private WebTestClient webTestClient;

    @MockitoBean
    private CliService cliService;

    @Test
    void givenValidBlockedAndNullRequests_whenExecuteCommand_thenReturnsExpectedHttpStatusAndPayload() {
        CliExecutionResult mockResult = CliExecutionResult.builder()
                .command("HGETALL user:101:profile")
                .executionTimeMs(1L)
                .result(CliResultValue.ofArray(List.of(
                        CliResultValue.ofString("name"),
                        CliResultValue.ofString("John Doe"))))
                .build();

        Mockito.doReturn(Mono.just(mockResult))
                .when(cliService)
                .executeCommand(INSTANCE_ID, DATABASE_INDEX, "HGETALL user:101:profile", false);
        Mockito.doReturn(Mono.error(new DangerousCommandException("Command FLUSHALL is blocked")))
                .when(cliService)
                .executeCommand(INSTANCE_ID, DATABASE_INDEX, "FLUSHALL", true);
        Mockito.doReturn(Mono.error(
                        new DangerousCommandException("Confirm O(N)", CliCommandRisk.EXPENSIVE)))
                .when(cliService)
                .executeCommand(INSTANCE_ID, DATABASE_INDEX, "LRANGE mylist 0 -1", false);
        Mockito.doReturn(Mono.error(new CliDisabledException()))
                .when(cliService)
                .executeCommand(INSTANCE_ID, DATABASE_INDEX, "PING", false);

        webTestClient
                .post()
                .uri(CLI_URI)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new CliCommandRequest("HGETALL user:101:profile", null))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.command")
                .isEqualTo("HGETALL user:101:profile")
                .jsonPath("$.executionTimeMs")
                .isEqualTo(1)
                .jsonPath("$.result.type")
                .isEqualTo("array");

        webTestClient
                .post()
                .uri(CLI_URI)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new CliCommandRequest("FLUSHALL", true))
                .exchange()
                .expectStatus()
                .isForbidden()
                .expectBody()
                .jsonPath("$.error")
                .isEqualTo("BLOCKED_COMMAND")
                .jsonPath("$.commandRisk")
                .doesNotExist();

        webTestClient
                .post()
                .uri(CLI_URI)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new CliCommandRequest("LRANGE mylist 0 -1", false))
                .exchange()
                .expectStatus()
                .isForbidden()
                .expectBody()
                .jsonPath("$.error")
                .isEqualTo("BLOCKED_COMMAND")
                .jsonPath("$.commandRisk")
                .isEqualTo("EXPENSIVE");

        webTestClient
                .post()
                .uri(CLI_URI)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new CliCommandRequest("PING", false))
                .exchange()
                .expectStatus()
                .isForbidden()
                .expectBody()
                .jsonPath("$.error")
                .isEqualTo("CLI_DISABLED");

        webTestClient
                .post()
                .uri(CLI_URI)
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.error")
                .isEqualTo("INVALID_REQUEST");
    }
}
