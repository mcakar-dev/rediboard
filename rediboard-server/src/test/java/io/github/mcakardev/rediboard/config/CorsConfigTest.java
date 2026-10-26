package io.github.mcakardev.rediboard.config;

import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.reactive.config.CorsRegistry;

class CorsConfigTest {

    private static class TestCorsRegistry extends CorsRegistry {
        @Override
        public Map<String, CorsConfiguration> getCorsConfigurations() {
            return super.getCorsConfigurations();
        }
    }

    @Test
    void givenCorsRegistry_whenAddCorsMappings_thenApiRouteConfiguredWithRestrictedOriginsAndGetMethod() {
        String[] origins = {"http://localhost:5173", "http://127.0.0.1:5173"};
        CorsConfig corsConfig = new CorsConfig(origins);
        TestCorsRegistry registry = new TestCorsRegistry();

        corsConfig.addCorsMappings(registry);

        Map<String, CorsConfiguration> configurations = registry.getCorsConfigurations();
        Assertions.assertThat(configurations).containsKey("/api/**");

        CorsConfiguration apiConfig = configurations.get("/api/**");
        Assertions.assertThat(apiConfig.getAllowedOrigins())
                .containsExactlyInAnyOrder("http://localhost:5173", "http://127.0.0.1:5173");
        Assertions.assertThat(apiConfig.getAllowedMethods())
                .containsExactly("GET", "POST", "PUT", "DELETE");
    }

    @Test
    void givenNullAllowedOrigins_whenAddCorsMappings_thenConfiguresEmptyAllowedOriginsWithoutException() {
        CorsConfig corsConfig = new CorsConfig(null);
        TestCorsRegistry registry = new TestCorsRegistry();

        corsConfig.addCorsMappings(registry);

        Map<String, CorsConfiguration> configurations = registry.getCorsConfigurations();
        Assertions.assertThat(configurations).containsKey("/api/**");
        Assertions.assertThat(configurations.get("/api/**").getAllowedOrigins()).isEmpty();
    }
}
