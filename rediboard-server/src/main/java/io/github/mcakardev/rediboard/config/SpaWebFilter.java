package io.github.mcakardev.rediboard.config;

import java.util.List;
import java.util.regex.Pattern;
import org.springframework.core.Ordered;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
public class SpaWebFilter implements WebFilter, Ordered {

    private static final int FILTER_ORDER = Ordered.HIGHEST_PRECEDENCE + 10;
    private static final String INDEX_HTML_PATH = "/index.html";
    private static final String PATH_SEPARATOR = "/";
    private static final String EXTENSION_SEPARATOR = ".";
    private static final List<String> BACKEND_PATH_PREFIXES =
            List.of("/api", "/api-docs", "/swagger-ui", "/webjars", "/v3/api-docs", "/ws");
    private static final Pattern STATIC_RESOURCE_PATTERN =
            Pattern.compile(
                    ".*\\.(js|css|html|json|ico|png|jpg|jpeg|svg|webp|woff|woff2|ttf|eot|map|webmanifest|txt)$",
                    Pattern.CASE_INSENSITIVE);

    @Override
    public int getOrder() {
        return FILTER_ORDER;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        if (shouldForwardToSpaIndex(request.getMethod(), path)) {
            ServerHttpRequest mutatedRequest = request.mutate().path(INDEX_HTML_PATH).build();
            return chain.filter(exchange.mutate().request(mutatedRequest).build());
        }
        return chain.filter(exchange);
    }

    private boolean shouldForwardToSpaIndex(HttpMethod method, String path) {
        return HttpMethod.GET.equals(method)
                && !isBackendRoute(path)
                && !hasFileExtension(path);
    }

    private boolean isBackendRoute(String path) {
        return BACKEND_PATH_PREFIXES.stream().anyMatch(prefix -> matchesPrefix(path, prefix));
    }

    private boolean matchesPrefix(String path, String prefix) {
        return path.equals(prefix)
                || path.startsWith(prefix + PATH_SEPARATOR)
                || path.startsWith(prefix + EXTENSION_SEPARATOR);
    }

    private boolean hasFileExtension(String path) {
        return STATIC_RESOURCE_PATTERN.matcher(path).matches();
    }
}
