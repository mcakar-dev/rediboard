package io.github.mcakardev.rediboard.config;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.Ordered;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class SpaWebFilterTest {

    private static final String INDEX_HTML_PATH = "/index.html";
    private static final String POST_API_PATH = "/instances";
    private static final int EXPECTED_FILTER_ORDER = Ordered.HIGHEST_PRECEDENCE + 10;

    @Mock
    private WebFilterChain filterChain;

    private final SpaWebFilter spaWebFilter = new SpaWebFilter();

    @Test
    void givenSpaWebFilter_whenGetOrder_thenReturnsExpectedPrecedence() {
        Assertions.assertThat(spaWebFilter.getOrder()).isEqualTo(EXPECTED_FILTER_ORDER);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/",
                "/instances",
                "/instances/local-redis/keys",
                "/instances/redis.prod.internal/keys",
                "/instances/local-redis/databases/0/keys/user.profile.v1",
                "/settings"
            })
    void givenGetSpaRoute_whenFilter_thenForwardsRequestToIndexHtml(String spaPath) {
        MockServerWebExchange exchange =
                MockServerWebExchange.from(MockServerHttpRequest.get(spaPath).build());
        Mockito.doReturn(Mono.empty())
                .when(filterChain)
                .filter(Mockito.any(ServerWebExchange.class));

        StepVerifier.create(spaWebFilter.filter(exchange, filterChain)).verifyComplete();

        ArgumentCaptor<ServerWebExchange> exchangeCaptor =
                ArgumentCaptor.forClass(ServerWebExchange.class);
        Mockito.verify(filterChain).filter(exchangeCaptor.capture());
        Assertions.assertThat(exchangeCaptor.getValue().getRequest().getURI().getPath())
                .isEqualTo(INDEX_HTML_PATH);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/api",
                "/api/instances",
                "/api-docs",
                "/api-docs/swagger-config",
                "/swagger-ui.html",
                "/swagger-ui/index.html",
                "/webjars/swagger-ui/index.html",
                "/v3/api-docs",
                "/ws/metrics",
                "/index.html",
                "/favicon.svg",
                "/assets/index-BV-bPBv7.js",
                "/assets/index-BSRjJYy_.css"
            })
    void givenBackendOrStaticAssetRoute_whenFilter_thenPreservesOriginalRequestPath(String path) {
        MockServerWebExchange exchange =
                MockServerWebExchange.from(MockServerHttpRequest.get(path).build());
        Mockito.doReturn(Mono.empty())
                .when(filterChain)
                .filter(Mockito.any(ServerWebExchange.class));

        StepVerifier.create(spaWebFilter.filter(exchange, filterChain)).verifyComplete();

        ArgumentCaptor<ServerWebExchange> exchangeCaptor =
                ArgumentCaptor.forClass(ServerWebExchange.class);
        Mockito.verify(filterChain).filter(exchangeCaptor.capture());
        Assertions.assertThat(exchangeCaptor.getValue().getRequest().getURI().getPath())
                .isEqualTo(path);
    }

    @Test
    void givenNonGetRequest_whenFilter_thenPreservesOriginalRequestPath() {
        MockServerWebExchange exchange =
                MockServerWebExchange.from(MockServerHttpRequest.post(POST_API_PATH).build());
        Mockito.doReturn(Mono.empty())
                .when(filterChain)
                .filter(Mockito.any(ServerWebExchange.class));

        StepVerifier.create(spaWebFilter.filter(exchange, filterChain)).verifyComplete();

        ArgumentCaptor<ServerWebExchange> exchangeCaptor =
                ArgumentCaptor.forClass(ServerWebExchange.class);
        Mockito.verify(filterChain).filter(exchangeCaptor.capture());
        Assertions.assertThat(exchangeCaptor.getValue().getRequest().getURI().getPath())
                .isEqualTo(POST_API_PATH);
    }
}
