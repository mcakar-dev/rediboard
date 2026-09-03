package io.github.mcakardev.rediboard.config;

import io.swagger.v3.oas.models.OpenAPI;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class OpenApiConfigTest {

    @Test
    void givenConfig_whenBeanCreated_thenInfoIsPopulated() {
        OpenAPI openApi = new OpenApiConfig().rediboardOpenApi();

        Assertions.assertThat(openApi.getInfo().getTitle()).isEqualTo("RediBoard API");
        Assertions.assertThat(openApi.getInfo().getVersion()).isEqualTo("0.1.0");
        Assertions.assertThat(openApi.getInfo().getLicense().getName()).isEqualTo("MIT");
    }
}
