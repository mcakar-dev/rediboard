package io.github.mcakardev.rediboard.config;

import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
public class SecurityHeadersWebFilter implements WebFilter, Ordered {

    private static final int FILTER_ORDER = Ordered.HIGHEST_PRECEDENCE + 5;
    private static final String HEADER_X_CONTENT_TYPE_OPTIONS = "X-Content-Type-Options";
    private static final String VALUE_NOSNIFF = "nosniff";
    private static final String HEADER_X_FRAME_OPTIONS = "X-Frame-Options";
    private static final String VALUE_DENY = "DENY";
    private static final String HEADER_REFERRER_POLICY = "Referrer-Policy";
    private static final String VALUE_NO_REFERRER = "no-referrer";
    private static final String HEADER_CONTENT_SECURITY_POLICY = "Content-Security-Policy";
    private static final String VALUE_CSP =
            "default-src 'self'; connect-src 'self' ws: wss:; img-src 'self' data:; style-src 'self' 'unsafe-inline'; script-src 'self'; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    @Override
    public int getOrder() {
        return FILTER_ORDER;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        HttpHeaders headers = exchange.getResponse().getHeaders();
        headers.set(HEADER_X_CONTENT_TYPE_OPTIONS, VALUE_NOSNIFF);
        headers.set(HEADER_X_FRAME_OPTIONS, VALUE_DENY);
        headers.set(HEADER_REFERRER_POLICY, VALUE_NO_REFERRER);
        headers.set(HEADER_CONTENT_SECURITY_POLICY, VALUE_CSP);
        return chain.filter(exchange);
    }
}
