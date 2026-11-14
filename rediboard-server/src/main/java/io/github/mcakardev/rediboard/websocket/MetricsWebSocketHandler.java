package io.github.mcakardev.rediboard.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.mcakardev.rediboard.mapper.MonitoringMapper;
import io.github.mcakardev.rediboard.model.dto.response.MetricsSnapshotResponse;
import io.github.mcakardev.rediboard.service.MonitoringService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.CloseStatus;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@RequiredArgsConstructor
public class MetricsWebSocketHandler implements WebSocketHandler {

    private static final Pattern METRICS_PATH_PATTERN = Pattern.compile("^/ws/instances/([^/]+)/metrics$");
    private static final int INSTANCE_ID_GROUP_INDEX = 1;

    private final MonitoringService monitoringService;
    private final MonitoringMapper monitoringMapper;
    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> handle(WebSocketSession session) {
        String instanceId = extractInstanceId(session.getHandshakeInfo().getUri().getPath());
        if (StringUtils.isBlank(instanceId)) {
            return session.close(CloseStatus.BAD_DATA);
        }
        Mono<Void> disconnectSignal = session.receive().then();
        Flux<WebSocketMessage> outboundMessages = monitoringService
                .streamInstanceMetrics(instanceId)
                .map(monitoringMapper::toMetricsSnapshotResponse)
                .flatMap(snapshot -> serializeSnapshot(session, instanceId, snapshot))
                .onErrorResume(error -> {
                    log.error("Streaming metrics failed for instance {}: {}", instanceId, error.getMessage(), error);
                    return session.close(CloseStatus.SERVER_ERROR).then(Mono.empty());
                })
                .takeUntilOther(disconnectSignal);
        return session.send(outboundMessages);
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
