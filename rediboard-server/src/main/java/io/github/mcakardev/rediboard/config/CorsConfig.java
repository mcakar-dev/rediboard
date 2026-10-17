package io.github.mcakardev.rediboard.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.config.CorsRegistry;
import org.springframework.web.reactive.config.WebFluxConfigurer;

@Configuration
public class CorsConfig implements WebFluxConfigurer {

    private static final String API_PATH_PATTERN = "/api/**";
    private static final String[] ALLOWED_ORIGINS = {
        "http://localhost:5173", "http://127.0.0.1:5173"
    };
    private static final String[] ALLOWED_METHODS = {
        "GET"
    };
    private static final String ALL_HEADERS = "*";
    private static final long MAX_AGE_SECONDS = 3600L;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping(API_PATH_PATTERN)
                .allowedOrigins(ALLOWED_ORIGINS)
                .allowedMethods(ALLOWED_METHODS)
                .allowedHeaders(ALL_HEADERS)
                .maxAge(MAX_AGE_SECONDS);
    }
}
