package io.github.mcakardev.rediboard.config;

import io.github.mcakardev.rediboard.websocket.MetricsWebSocketHandler;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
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
    private static final String ORIGIN_WILDCARD = "*";

    @Test
    void givenWebSocketConfigWithWildcard_whenCreateBeans_thenStripsWildcardAndRestrictsMethodToGet() {
        WebSocketConfig config = new WebSocketConfig();
        MetricsWebSocketHandler handler = Mockito.mock(MetricsWebSocketHandler.class);
        String[] allowedOrigins = {" " + ORIGIN_LOCALHOST + " ", ORIGIN_WILDCARD, ORIGIN_LOOPBACK};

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

        MockServerWebExchange wildcardOriginExchange = MockServerWebExchange.from(MockServerHttpRequest.get(
                        SAMPLE_WS_REQUEST_PATH)
                .header(HttpHeaders.ORIGIN, ORIGIN_MALICIOUS)
                .build());
        StepVerifier.create(urlMapping.getHandler(wildcardOriginExchange))
                .assertNext(corsRejectionHandler -> Assertions.assertThat(corsRejectionHandler).isNotSameAs(handler))
                .verifyComplete();
        Assertions.assertThat(wildcardOriginExchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        MockServerWebExchange postPreflightExchange = MockServerWebExchange.from(MockServerHttpRequest.options(
                        SAMPLE_WS_REQUEST_PATH)
                .header(HttpHeaders.ORIGIN, ORIGIN_LOOPBACK)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.POST.name())
                .build());
        StepVerifier.create(urlMapping.getHandler(postPreflightExchange))
                .assertNext(corsRejectionHandler -> Assertions.assertThat(corsRejectionHandler).isNotSameAs(handler))
                .verifyComplete();
        Assertions.assertThat(postPreflightExchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        MockServerWebExchange getPreflightExchange = MockServerWebExchange.from(MockServerHttpRequest.options(
                        SAMPLE_WS_REQUEST_PATH)
                .header(HttpHeaders.ORIGIN, ORIGIN_LOOPBACK)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.GET.name())
                .build());
        StepVerifier.create(urlMapping.getHandler(getPreflightExchange))
                .assertNext(corsPreflightHandler -> Assertions.assertThat(corsPreflightHandler).isNotSameAs(handler))
                .verifyComplete();
        Assertions.assertThat(getPreflightExchange.getResponse().getHeaders().getAccessControlAllowMethods())
                .containsExactly(HttpMethod.GET);
        Assertions.assertThat(adapter).isNotNull();
    }
}
