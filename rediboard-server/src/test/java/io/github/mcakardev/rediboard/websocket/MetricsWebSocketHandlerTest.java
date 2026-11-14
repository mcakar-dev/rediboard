package io.github.mcakardev.rediboard.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.github.mcakardev.rediboard.mapper.MonitoringMapper;
import io.github.mcakardev.rediboard.model.domain.RedisKeyspaceStats;
import io.github.mcakardev.rediboard.model.domain.RedisMetricsSnapshot;
import io.github.mcakardev.rediboard.model.dto.response.KeyspaceDatabaseStatsResponse;
import io.github.mcakardev.rediboard.model.dto.response.MetricsSnapshotResponse;
import io.github.mcakardev.rediboard.service.MonitoringService;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.reactivestreams.Publisher;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.socket.CloseStatus;
import org.springframework.web.reactive.socket.HandshakeInfo;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class MetricsWebSocketHandlerTest {

    private static final String VALID_WS_URI = "ws://localhost:8080/ws/instances/localhost-6379-0/metrics";
    private static final String INVALID_WS_URI = "ws://localhost:8080/ws/invalid";
    private static final String INSTANCE_ID = "localhost-6379-0";
    private static final Instant SAMPLE_TIMESTAMP = Instant.parse("2026-11-04T19:00:00Z");

    @Mock
    private MonitoringService monitoringService;

    @Mock
    private MonitoringMapper monitoringMapper;

    @Mock
    private WebSocketSession session;

    private ObjectMapper objectMapper;
    private MetricsWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        handler = new MetricsWebSocketHandler(monitoringService, monitoringMapper, objectMapper);
    }

    private static HandshakeInfo createHandshakeInfo(String uriString) {
        return new HandshakeInfo(URI.create(uriString), new HttpHeaders(), Mono.empty(), null);
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenValidMetricsWebSocketSession_whenHandle_thenStreamsSerializedSnapshotsUntilCompleted() {
        RedisMetricsSnapshot domainSnapshot = RedisMetricsSnapshot.builder()
                .timestamp(SAMPLE_TIMESTAMP)
                .uptimeSeconds(120L)
                .connectedClients(4L)
                .usedMemory(4096L)
                .usedMemoryHuman("4.00K")
                .opsPerSec(25L)
                .hitRate(0.9)
                .totalKeys(50L)
                .keyspace(Map.of("db0", new RedisKeyspaceStats(50L, 5L, 1000L)))
                .build();

        MetricsSnapshotResponse dtoSnapshot = new MetricsSnapshotResponse(
                SAMPLE_TIMESTAMP,
                120L,
                4L,
                4096L,
                "4.00K",
                25L,
                0.9,
                50L,
                Map.of("db0", new KeyspaceDatabaseStatsResponse(50L, 5L, 1000L)));

        Mockito.doReturn(createHandshakeInfo(VALID_WS_URI)).when(session).getHandshakeInfo();
        Mockito.doReturn(Flux.never()).when(session).receive();
        Mockito.doReturn(Flux.just(domainSnapshot)).when(monitoringService).streamInstanceMetrics(Mockito.anyString());
        Mockito.doReturn(dtoSnapshot)
                .when(monitoringMapper)
                .toMetricsSnapshotResponse(Mockito.any(RedisMetricsSnapshot.class));
        Mockito.doAnswer(invocation -> {
                    String payload = invocation.getArgument(0, String.class);
                    return new WebSocketMessage(
                            WebSocketMessage.Type.TEXT,
                            DefaultDataBufferFactory.sharedInstance.wrap(payload.getBytes(StandardCharsets.UTF_8)));
                })
                .when(session)
                .textMessage(Mockito.anyString());
        Mockito.doAnswer(invocation -> {
                    Publisher<WebSocketMessage> publisher = invocation.getArgument(0, Publisher.class);
                    return Flux.from(publisher).then();
                })
                .when(session)
                .send(Mockito.any());

        StepVerifier.create(handler.handle(session)).verifyComplete();

        ArgumentCaptor<String> idCaptor = ArgumentCaptor.forClass(String.class);
        Mockito.verify(monitoringService).streamInstanceMetrics(idCaptor.capture());
        Assertions.assertThat(idCaptor.getValue()).isEqualTo(INSTANCE_ID);

        ArgumentCaptor<String> textCaptor = ArgumentCaptor.forClass(String.class);
        Mockito.verify(session).textMessage(textCaptor.capture());
        Assertions.assertThat(textCaptor.getValue()).contains("\"connectedClients\":4");
    }

    @Test
    void givenInvalidPathOrSerializationFailureOrStreamError_whenHandle_thenClosesSessionGracefully()
            throws JsonProcessingException {
        Mockito.doReturn(createHandshakeInfo(INVALID_WS_URI)).when(session).getHandshakeInfo();
        Mockito.doReturn(Mono.empty()).when(session).close(Mockito.any(CloseStatus.class));

        StepVerifier.create(handler.handle(session)).verifyComplete();
        Mockito.verify(session).close(CloseStatus.BAD_DATA);

        ObjectMapper failingMapper = Mockito.mock(ObjectMapper.class);
        MetricsWebSocketHandler handlerWithFailingMapper =
                new MetricsWebSocketHandler(monitoringService, monitoringMapper, failingMapper);

        RedisMetricsSnapshot domainSnapshot = RedisMetricsSnapshot.builder()
                .timestamp(SAMPLE_TIMESTAMP)
                .build();
        MetricsSnapshotResponse dtoSnapshot = new MetricsSnapshotResponse(
                SAMPLE_TIMESTAMP, 0L, 0L, 0L, "0B", 0L, 0.0, 0L, Map.of());

        Mockito.doReturn(createHandshakeInfo(VALID_WS_URI)).when(session).getHandshakeInfo();
        Mockito.doReturn(Flux.never()).when(session).receive();
        Mockito.doReturn(Flux.just(domainSnapshot)).when(monitoringService).streamInstanceMetrics(Mockito.anyString());
        Mockito.doReturn(dtoSnapshot)
                .when(monitoringMapper)
                .toMetricsSnapshotResponse(Mockito.any(RedisMetricsSnapshot.class));
        Mockito.doThrow(new JsonProcessingException("boom") {})
                .when(failingMapper)
                .writeValueAsString(Mockito.any());
        Mockito.doAnswer(invocation -> {
                    Publisher<WebSocketMessage> publisher = invocation.getArgument(0);
                    return Flux.from(publisher).then();
                })
                .when(session)
                .send(Mockito.any());

        StepVerifier.create(handlerWithFailingMapper.handle(session)).verifyComplete();

        Mockito.doReturn(Flux.error(new IllegalStateException("Stream failure")))
                .when(monitoringService)
                .streamInstanceMetrics(Mockito.anyString());

        StepVerifier.create(handler.handle(session)).verifyComplete();
        Mockito.verify(session).close(CloseStatus.SERVER_ERROR);
    }
}
