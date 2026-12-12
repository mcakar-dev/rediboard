package io.github.mcakardev.rediboard.config;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SecurityHeadersWebFilterTest {

    private static final String EXPECTED_CSP =
            "default-src 'self'; connect-src 'self' ws: wss:; img-src 'self' data:; style-src 'self' 'unsafe-inline'; script-src 'self'; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    private final SecurityHeadersWebFilter filter = new SecurityHeadersWebFilter();

    @Test
    void givenAnyRequest_whenFiltered_thenSetsSecurityHeadersAndDelegatesToChain() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/instances").build());
        WebFilterChain chain = Mockito.mock(WebFilterChain.class);
        Mockito.doReturn(Mono.empty()).when(chain).filter(exchange);

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        HttpHeaders headers = exchange.getResponse().getHeaders();
        Assertions.assertThat(headers.getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        Assertions.assertThat(headers.getFirst("X-Frame-Options")).isEqualTo("DENY");
        Assertions.assertThat(headers.getFirst("Referrer-Policy")).isEqualTo("no-referrer");
        Assertions.assertThat(headers.getFirst("Content-Security-Policy")).isEqualTo(EXPECTED_CSP);
        Assertions.assertThat(filter.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE + 5);
        Mockito.verify(chain).filter(exchange);
    }
}
