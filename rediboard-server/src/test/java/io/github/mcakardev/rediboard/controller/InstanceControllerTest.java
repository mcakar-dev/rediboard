package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.GlobalExceptionHandler;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.mapper.InstanceMapper;
import io.github.mcakardev.rediboard.model.domain.ConnectionTestResult;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.dto.response.ConnectionTestResponse;
import io.github.mcakardev.rediboard.model.dto.response.ErrorResponse;
import io.github.mcakardev.rediboard.model.dto.response.InstanceSummaryResponse;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.github.mcakardev.rediboard.service.InstanceService;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@WebFluxTest(InstanceController.class)
@Import(GlobalExceptionHandler.class)
class InstanceControllerTest {

    private static final String INSTANCE_ID = "local-redis";
    private static final String INSTANCE_NAME = "Local Redis";
    private static final String INSTANCE_HOST = "localhost";
    private static final int INSTANCE_PORT = 6379;
    private static final String INSTANCES_URI = "/api/instances";
    private static final String TEST_CONNECTION_URI = "/api/instances/local-redis/test";
    private static final long LATENCY_MS = 2L;
    private static final String REDIS_VERSION = "7.2.4";
    private static final int DEFAULT_DATABASES = 16;

    private final WebTestClient webTestClient;

    @MockitoBean
    private InstanceService instanceService;

    @MockitoBean
    private InstanceMapper instanceMapper;

    @Autowired
    InstanceControllerTest(WebTestClient webTestClient) {
        this.webTestClient = webTestClient;
    }

    @Test
    void givenConfiguredInstances_whenGetInstances_thenReturnsMappedSummaries() {
        RedisInstance domain = new RedisInstance(
                INSTANCE_ID, INSTANCE_NAME, INSTANCE_HOST, INSTANCE_PORT, false, false, RedisMode.STANDALONE,
                ConnectionStatus.CONNECTED);
        RedisInstance expectedDomain = new RedisInstance(
                INSTANCE_ID, INSTANCE_NAME, INSTANCE_HOST, INSTANCE_PORT, false, false, RedisMode.STANDALONE,
                ConnectionStatus.CONNECTED);
        InstanceSummaryResponse mockResponse = new InstanceSummaryResponse(
                INSTANCE_ID, INSTANCE_NAME, INSTANCE_HOST, INSTANCE_PORT, ConnectionStatus.CONNECTED,
                RedisMode.STANDALONE, false);
        InstanceSummaryResponse expectedResponse = new InstanceSummaryResponse(
                INSTANCE_ID, INSTANCE_NAME, INSTANCE_HOST, INSTANCE_PORT, ConnectionStatus.CONNECTED,
                RedisMode.STANDALONE, false);

        Mockito.doReturn(Flux.just(domain)).when(instanceService).listInstances();
        Mockito.doReturn(mockResponse).when(instanceMapper).toResponse(Mockito.any(RedisInstance.class));

        webTestClient
                .get()
                .uri(INSTANCES_URI)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBodyList(InstanceSummaryResponse.class)
                .isEqualTo(List.of(expectedResponse));

        ArgumentCaptor<RedisInstance> domainCaptor = ArgumentCaptor.forClass(RedisInstance.class);
        Mockito.verify(instanceMapper).toResponse(domainCaptor.capture());
        Assertions.assertThat(domainCaptor.getValue()).usingRecursiveComparison().isEqualTo(expectedDomain);
    }

    @Test
    void givenReachableInstance_whenPostTestConnection_thenReturns200WithMappedResponse() {
        ConnectionTestResult result =
                new ConnectionTestResult(true, LATENCY_MS, REDIS_VERSION, RedisMode.STANDALONE, DEFAULT_DATABASES);
        ConnectionTestResult expectedResult =
                new ConnectionTestResult(true, LATENCY_MS, REDIS_VERSION, RedisMode.STANDALONE, DEFAULT_DATABASES);
        ConnectionTestResponse mockResponse =
                new ConnectionTestResponse(true, LATENCY_MS, REDIS_VERSION, RedisMode.STANDALONE, DEFAULT_DATABASES);
        ConnectionTestResponse expectedResponse =
                new ConnectionTestResponse(true, LATENCY_MS, REDIS_VERSION, RedisMode.STANDALONE, DEFAULT_DATABASES);

        Mockito.doReturn(Mono.just(result)).when(instanceService).testConnection(Mockito.anyString());
        Mockito.doReturn(mockResponse).when(instanceMapper).toTestResponse(Mockito.any(ConnectionTestResult.class));

        webTestClient
                .post()
                .uri(TEST_CONNECTION_URI)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(ConnectionTestResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));

        ArgumentCaptor<String> idCaptor = ArgumentCaptor.forClass(String.class);
        Mockito.verify(instanceService).testConnection(idCaptor.capture());
        Assertions.assertThat(idCaptor.getValue()).isEqualTo(INSTANCE_ID);

        ArgumentCaptor<ConnectionTestResult> resultCaptor = ArgumentCaptor.forClass(ConnectionTestResult.class);
        Mockito.verify(instanceMapper).toTestResponse(resultCaptor.capture());
        Assertions.assertThat(resultCaptor.getValue()).usingRecursiveComparison().isEqualTo(expectedResult);
    }

    @Test
    void givenUnknownInstance_whenPostTestConnection_thenReturns404InstanceNotFound() {
        Mockito.doReturn(Mono.error(new InstanceNotFoundException(INSTANCE_ID)))
                .when(instanceService)
                .testConnection(Mockito.anyString());

        webTestClient
                .post()
                .uri(TEST_CONNECTION_URI)
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody(ErrorResponse.class)
                .value(error -> {
                    Assertions.assertThat(error.error()).isEqualTo(ErrorCode.INSTANCE_NOT_FOUND.name());
                    Assertions.assertThat(error.path()).isEqualTo(TEST_CONNECTION_URI);
                });
    }

    @Test
    void givenUnreachableInstance_whenPostTestConnection_thenReturns503ConnectionFailed() {
        Mockito.doReturn(Mono.error(new ConnectionException(INSTANCE_ID, "Timed out", new IllegalStateException())))
                .when(instanceService)
                .testConnection(Mockito.anyString());

        webTestClient
                .post()
                .uri(TEST_CONNECTION_URI)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody(ErrorResponse.class)
                .value(error -> {
                    Assertions.assertThat(error.error()).isEqualTo(ErrorCode.CONNECTION_FAILED.name());
                    Assertions.assertThat(error.path()).isEqualTo(TEST_CONNECTION_URI);
                });
    }
}
