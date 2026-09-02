package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.InstanceMapper;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.dto.response.InstanceSummaryResponse;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.github.mcakardev.rediboard.service.InstanceService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

@WebFluxTest(InstanceController.class)
class InstanceControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private InstanceService instanceService;

    @MockBean
    private InstanceMapper instanceMapper;

    @Test
    void givenConfiguredInstances_whenGetInstances_thenReturnsMappedSummaries() {
        RedisInstance domain = new RedisInstance(
                "local-redis", "Local Redis", "localhost", 6379, false, false, RedisMode.STANDALONE,
                ConnectionStatus.CONNECTED);
        InstanceSummaryResponse response = new InstanceSummaryResponse(
                "local-redis", "Local Redis", "localhost", 6379, ConnectionStatus.CONNECTED, RedisMode.STANDALONE,
                false);
        Mockito.doReturn(Flux.just(domain)).when(instanceService).listInstances();
        Mockito.doReturn(response).when(instanceMapper).toResponse(domain);

        webTestClient
                .get()
                .uri("/api/instances")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBodyList(InstanceSummaryResponse.class)
                .isEqualTo(List.of(response));
    }
}
