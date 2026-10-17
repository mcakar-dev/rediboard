package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.InstanceMapper;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.dto.response.InstanceSummaryResponse;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.github.mcakardev.rediboard.service.InstanceService;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

@WebFluxTest(InstanceController.class)
class InstanceControllerTest {

    private static final String INSTANCE_ID = "local-redis";
    private static final String INSTANCE_NAME = "Local Redis";
    private static final String INSTANCE_HOST = "localhost";
    private static final int INSTANCE_PORT = 6379;
    private static final String INSTANCES_URI = "/api/instances";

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
}
