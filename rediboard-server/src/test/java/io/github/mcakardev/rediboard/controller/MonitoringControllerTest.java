package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.exception.GlobalExceptionHandler;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.mapper.MonitoringMapper;
import io.github.mcakardev.rediboard.model.domain.RedisInstanceInfo;
import io.github.mcakardev.rediboard.model.domain.RedisKeyspaceStats;
import io.github.mcakardev.rediboard.model.dto.response.ErrorResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeyspaceDatabaseStatsResponse;
import io.github.mcakardev.rediboard.model.dto.response.RedisInfoResponse;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import io.github.mcakardev.rediboard.service.MonitoringService;
import java.time.Instant;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(MonitoringController.class)
@Import(GlobalExceptionHandler.class)
class MonitoringControllerTest {

    private static final String INSTANCE_ID = "localhost-6379-0";
    private static final String INFO_URI = "/api/instances/localhost-6379-0/info";
    private static final Instant SAMPLE_TIMESTAMP = Instant.parse("2026-11-04T19:00:00Z");

    private final WebTestClient webTestClient;

    @MockitoBean
    private MonitoringService monitoringService;

    @MockitoBean
    private MonitoringMapper monitoringMapper;

    @Autowired
    MonitoringControllerTest(WebTestClient webTestClient) {
        this.webTestClient = webTestClient;
    }

    @Test
    void givenReachableInstance_whenGetInstanceInfo_thenReturns200WithMappedResponse() {
        RedisInstanceInfo domainInfo = RedisInstanceInfo.builder()
                .instanceId(INSTANCE_ID)
                .timestamp(SAMPLE_TIMESTAMP)
                .version("7.2.4")
                .mode("standalone")
                .os("Linux")
                .uptimeSeconds(3600L)
                .connectedClients(10L)
                .usedMemory(1024L)
                .usedMemoryHuman("1.00K")
                .usedMemoryPeak(2048L)
                .maxMemory(0L)
                .maxMemoryHuman("0B")
                .maxMemoryPolicy("noeviction")
                .opsPerSec(15L)
                .keyspaceHits(80L)
                .keyspaceMisses(20L)
                .hitRate(0.8)
                .totalKeys(5L)
                .keyspace(Map.of("db0", new RedisKeyspaceStats(5L, 1L, 1000L)))
                .sections(Map.of("server", Map.of("redis_version", "7.2.4")))
                .build();

        RedisInfoResponse mockResponse = new RedisInfoResponse(
                INSTANCE_ID,
                SAMPLE_TIMESTAMP,
                "7.2.4",
                "standalone",
                "Linux",
                3600L,
                10L,
                1024L,
                "1.00K",
                2048L,
                0L,
                "0B",
                "noeviction",
                15L,
                80L,
                20L,
                0.8,
                5L,
                Map.of("db0", new KeyspaceDatabaseStatsResponse(5L, 1L, 1000L)),
                Map.of("server", Map.of("redis_version", "7.2.4")));

        RedisInfoResponse expectedResponse = new RedisInfoResponse(
                INSTANCE_ID,
                SAMPLE_TIMESTAMP,
                "7.2.4",
                "standalone",
                "Linux",
                3600L,
                10L,
                1024L,
                "1.00K",
                2048L,
                0L,
                "0B",
                "noeviction",
                15L,
                80L,
                20L,
                0.8,
                5L,
                Map.of("db0", new KeyspaceDatabaseStatsResponse(5L, 1L, 1000L)),
                Map.of("server", Map.of("redis_version", "7.2.4")));

        Mockito.doReturn(Mono.just(domainInfo))
                .when(monitoringService)
                .getInstanceInfo(Mockito.anyString(), Mockito.anyString());
        Mockito.doReturn(mockResponse)
                .when(monitoringMapper)
                .toInfoResponse(Mockito.any(RedisInstanceInfo.class));

        webTestClient
                .get()
                .uri(INFO_URI)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(RedisInfoResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));

        ArgumentCaptor<String> idCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> sectionCaptor = ArgumentCaptor.forClass(String.class);
        Mockito.verify(monitoringService).getInstanceInfo(idCaptor.capture(), sectionCaptor.capture());
        Assertions.assertThat(idCaptor.getValue()).isEqualTo(INSTANCE_ID);
        Assertions.assertThat(sectionCaptor.getValue()).isEqualTo("all");
    }

    @Test
    void givenUnknownInstanceOrInvalidSection_whenGetInstanceInfo_thenReturnsExpectedErrorResponse() {
        Mockito.doReturn(Mono.error(new InstanceNotFoundException(INSTANCE_ID)))
                .when(monitoringService)
                .getInstanceInfo(Mockito.anyString(), Mockito.anyString());

        webTestClient
                .get()
                .uri(INFO_URI)
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody(ErrorResponse.class)
                .value(error -> Assertions.assertThat(error.error()).isEqualTo(ErrorCode.INSTANCE_NOT_FOUND.name()));

        Mockito.doReturn(Mono.error(new IllegalArgumentException("Unsupported Redis INFO section: bad")))
                .when(monitoringService)
                .getInstanceInfo(Mockito.anyString(), Mockito.anyString());

        webTestClient
                .get()
                .uri(INFO_URI + "?section=bad")
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody(ErrorResponse.class)
                .value(error -> Assertions.assertThat(error.error()).isEqualTo(ErrorCode.INVALID_REQUEST.name()));
    }
}
