package io.github.mcakardev.rediboard.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.mapper.MonitoringMapper;
import io.github.mcakardev.rediboard.model.dto.response.MetricsSnapshotResponse;
import io.github.mcakardev.rediboard.service.MonitoringService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.CloseStatus;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Component
public class MetricsWebSocketHandler implements WebSocketHandler {

    private static final Pattern METRICS_PATH_PATTERN = Pattern.compile("^/ws/instances/([^/]+)/metrics$");
    private static final int INSTANCE_ID_GROUP_INDEX = 1;
    private static final int DEFAULT_MAX_CONCURRENT_SESSIONS = 100;

    private final MonitoringService monitoringService;
    private final MonitoringMapper monitoringMapper;
    private final ObjectMapper objectMapper;
    private final int maxConcurrentSessions;
    private final Semaphore sessionPermits;

    public MetricsWebSocketHandler(
            MonitoringService monitoringService,
            MonitoringMapper monitoringMapper,
            ObjectMapper objectMapper,
            @Value("${rediboard.monitoring.max-ws-sessions:100}") int maxConcurrentSessions) {
        this.monitoringService = monitoringService;
        this.monitoringMapper = monitoringMapper;
        this.objectMapper = objectMapper;
        this.maxConcurrentSessions =
                maxConcurrentSessions > 0 ? maxConcurrentSessions : DEFAULT_MAX_CONCURRENT_SESSIONS;
        this.sessionPermits = new Semaphore(this.maxConcurrentSessions);
    }

    @Override
    public Mono<Void> handle(WebSocketSession session) {
        String instanceId = extractInstanceId(session.getHandshakeInfo().getUri().getPath());
        if (StringUtils.isBlank(instanceId)) {
            return session.close(CloseStatus.BAD_DATA);
        }
        return Mono.defer(() -> handleAuthorizedSession(session, instanceId));
    }

    private Mono<Void> handleAuthorizedSession(WebSocketSession session, String instanceId) {
        if (!sessionPermits.tryAcquire()) {
            log.warn(
                    "Rejecting metrics WebSocket connection for instance {}: max concurrent sessions ({}) reached",
                    instanceId,
                    maxConcurrentSessions);
            return session.close(CloseStatus.SERVICE_OVERLOAD);
        }
        AtomicBoolean permitReleased = new AtomicBoolean(false);
        try {
            Mono<Void> disconnectSignal = session.receive()
                    .doOnNext(WebSocketMessage::release)
                    .then();
            Flux<WebSocketMessage> outboundMessages = monitoringService
                    .streamInstanceMetrics(instanceId)
                    .onBackpressureLatest()
                    .map(monitoringMapper::toMetricsSnapshotResponse)
                    .flatMap(snapshot -> serializeSnapshot(session, instanceId, snapshot))
                    .onErrorResume(InstanceNotFoundException.class, error -> {
                        log.warn("Closing metrics WebSocket for unknown instance {}: {}", instanceId, error.getMessage());
                        return session.close(CloseStatus.POLICY_VIOLATION).then(Mono.empty());
                    })
                    .onErrorResume(RuntimeException.class, error -> {
                        log.error("Streaming metrics failed for instance {}: {}", instanceId, error.getMessage(), error);
                        return session.close(CloseStatus.SERVER_ERROR).then(Mono.empty());
                    })
                    .takeUntilOther(disconnectSignal);
            return session.send(outboundMessages)
                    .doFinally(signal -> releasePermitOnce(permitReleased));
        } catch (RuntimeException ex) {
            releasePermitOnce(permitReleased);
            return Mono.error(ex);
        }
    }

    private void releasePermitOnce(AtomicBoolean permitReleased) {
        if (permitReleased.compareAndSet(false, true)) {
            sessionPermits.release();
        }
    }

    private String extractInstanceId(String path) {
        Matcher matcher = METRICS_PATH_PATTERN.matcher(path);
        return matcher.matches() ? matcher.group(INSTANCE_ID_GROUP_INDEX) : StringUtils.EMPTY;
    }

    private Mono<WebSocketMessage> serializeSnapshot(
            WebSocketSession session, String instanceId, MetricsSnapshotResponse snapshot) {
        try {
            String json = objectMapper.writeValueAsString(snapshot);
            return Mono.just(session.textMessage(json));
        } catch (JsonProcessingException ex) {
            log.error("Failed to serialize metrics snapshot for instance {}", instanceId, ex);
            return Mono.empty();
        }
    }
}
