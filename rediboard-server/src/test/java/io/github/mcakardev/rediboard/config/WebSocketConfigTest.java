package io.github.mcakardev.rediboard.config;

import io.github.mcakardev.rediboard.websocket.MetricsWebSocketHandler;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.reactive.handler.SimpleUrlHandlerMapping;
import org.springframework.web.reactive.socket.server.support.WebSocketHandlerAdapter;
import reactor.test.StepVerifier;

class WebSocketConfigTest {

    private static final String EXPECTED_PATTERN = "/ws/instances/*/metrics";
    private static final String SAMPLE_WS_REQUEST_PATH = "http://localhost:8080/ws/instances/local-redis/metrics";
    private static final String ORIGIN_LOCALHOST = "http://localhost:5173";
    private static final String ORIGIN_LOOPBACK = "http://127.0.0.1:5173";
    private static final String ORIGIN_MALICIOUS = "http://evil.example.com";

    @Test
    void givenWebSocketConfig_whenCreateBeans_thenRegistersExpectedUrlMappingCorsAndAdapter() {
        WebSocketConfig config = new WebSocketConfig();
        MetricsWebSocketHandler handler = Mockito.mock(MetricsWebSocketHandler.class);
        String[] allowedOrigins = {ORIGIN_LOCALHOST, ORIGIN_LOOPBACK};

        HandlerMapping mapping = config.webSocketHandlerMapping(handler, allowedOrigins);
        WebSocketHandlerAdapter adapter = config.webSocketHandlerAdapter();

        Assertions.assertThat(mapping).isInstanceOf(SimpleUrlHandlerMapping.class);
        SimpleUrlHandlerMapping urlMapping = (SimpleUrlHandlerMapping) mapping;
        urlMapping.initApplicationContext();
        Assertions.assertThat(urlMapping.getUrlMap().get(EXPECTED_PATTERN)).isSameAs(handler);
        Assertions.assertThat(urlMapping.getOrder()).isEqualTo(-1);

        MockServerWebExchange allowedExchange = MockServerWebExchange.from(MockServerHttpRequest.get(
                        SAMPLE_WS_REQUEST_PATH)
                .header(HttpHeaders.ORIGIN, ORIGIN_LOCALHOST)
                .build());
        StepVerifier.create(urlMapping.getHandler(allowedExchange))
                .expectNext(handler)
                .verifyComplete();
        Assertions.assertThat(allowedExchange.getResponse().getHeaders().getAccessControlAllowOrigin())
                .isEqualTo(ORIGIN_LOCALHOST);

        MockServerWebExchange rejectedExchange = MockServerWebExchange.from(MockServerHttpRequest.get(
                        SAMPLE_WS_REQUEST_PATH)
                .header(HttpHeaders.ORIGIN, ORIGIN_MALICIOUS)
                .build());
        StepVerifier.create(urlMapping.getHandler(rejectedExchange))
                .assertNext(corsRejectionHandler -> Assertions.assertThat(corsRejectionHandler).isNotSameAs(handler))
                .verifyComplete();
        Assertions.assertThat(rejectedExchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        Assertions.assertThat(adapter).isNotNull();
    }
}
