package io.github.mcakardev.rediboard.config;

import io.github.mcakardev.rediboard.websocket.MetricsWebSocketHandler;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.reactive.handler.SimpleUrlHandlerMapping;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.server.support.WebSocketHandlerAdapter;

@Configuration
public class WebSocketConfig {

    private static final String METRICS_WS_PATH = "/ws/instances/*/metrics";
    private static final int HANDLER_MAPPING_ORDER = -1;
    private static final String ALLOWED_ORIGINS_PROPERTY =
            "${rediboard.cors.allowed-origins:http://localhost:5173,http://127.0.0.1:5173}";
    private static final String ALL_WILDCARD = "*";

    @Bean
    public HandlerMapping webSocketHandlerMapping(
            MetricsWebSocketHandler metricsWebSocketHandler,
            @Value(ALLOWED_ORIGINS_PROPERTY) String[] allowedOrigins) {
        SimpleUrlHandlerMapping mapping = new SimpleUrlHandlerMapping();
        mapping.setUrlMap(Map.<String, WebSocketHandler>of(METRICS_WS_PATH, metricsWebSocketHandler));
        mapping.setOrder(HANDLER_MAPPING_ORDER);

        CorsConfiguration corsConfig = new CorsConfiguration();
        corsConfig.setAllowedOrigins(CorsOriginNormalizer.normalize(allowedOrigins, true));
        corsConfig.addAllowedMethod(HttpMethod.GET.name());
        corsConfig.addAllowedHeader(ALL_WILDCARD);
        mapping.setCorsConfigurations(Map.of(METRICS_WS_PATH, corsConfig));

        return mapping;
    }

    @Bean
    public WebSocketHandlerAdapter webSocketHandlerAdapter() {
        return new WebSocketHandlerAdapter();
    }
}
