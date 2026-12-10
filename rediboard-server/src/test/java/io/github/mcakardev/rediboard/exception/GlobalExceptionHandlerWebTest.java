package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.controller.CliController;
import io.github.mcakardev.rediboard.mapper.CliMapper;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import io.github.mcakardev.rediboard.service.CliService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

@WebFluxTest(controllers = CliController.class)
@Import(GlobalExceptionHandler.class)
class GlobalExceptionHandlerWebTest {

    private static final String CLI_URI = "/api/instances/local-redis/databases/0/cli";

    private final WebTestClient webTestClient;

    @MockitoBean
    private CliService cliService;

    @MockitoBean
    private CliMapper cliMapper;

    @Autowired
    GlobalExceptionHandlerWebTest(WebTestClient webTestClient) {
        this.webTestClient = webTestClient;
    }

    @Test
    void givenMalformedJsonBlankCommandTypeMismatchAndUnknownRoute_whenRequested_thenReturns4xxInsteadOf500() {
        webTestClient
                .post()
                .uri(CLI_URI)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{invalid-json")
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.error")
                .isEqualTo(ErrorCode.INVALID_REQUEST.name())
                .jsonPath("$.message")
                .isEqualTo("Malformed or missing request input");

        webTestClient
                .post()
                .uri(CLI_URI)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"command\":\"   \"}")
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.error")
                .isEqualTo(ErrorCode.INVALID_REQUEST.name())
                .jsonPath("$.message")
                .isEqualTo("CLI command must not be blank");

        webTestClient
                .post()
                .uri("/api/instances/local-redis/databases/notanumber/cli")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"command\":\"PING\"}")
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.error")
                .isEqualTo(ErrorCode.INVALID_REQUEST.name());

        webTestClient
                .get()
                .uri("/api/nonexistent-endpoint")
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody()
                .jsonPath("$.error")
                .isEqualTo(ErrorCode.INVALID_REQUEST.name());
    }
}
