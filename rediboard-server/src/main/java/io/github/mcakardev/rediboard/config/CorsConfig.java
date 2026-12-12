package io.github.mcakardev.rediboard.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.config.CorsRegistry;
import org.springframework.web.reactive.config.WebFluxConfigurer;

@Configuration
public class CorsConfig implements WebFluxConfigurer {

    private static final String API_PATH_PATTERN = "/api/**";
    private static final String ALLOWED_ORIGINS_PROPERTY =
            "${rediboard.cors.allowed-origins:http://localhost:5173,http://127.0.0.1:5173}";
    private static final String[] ALLOWED_METHODS = {"GET", "POST", "PUT", "DELETE"};
    private static final String ALL_HEADERS = "*";
    private static final long MAX_AGE_SECONDS = 3600L;

    private final List<String> allowedOrigins;

    public CorsConfig(@Value(ALLOWED_ORIGINS_PROPERTY) String[] allowedOrigins) {
        this.allowedOrigins = CorsOriginNormalizer.normalize(allowedOrigins, false);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping(API_PATH_PATTERN)
                .allowedOrigins(allowedOrigins.toArray(String[]::new))
                .allowedMethods(ALLOWED_METHODS)
                .allowedHeaders(ALL_HEADERS)
                .maxAge(MAX_AGE_SECONDS);
    }
}
