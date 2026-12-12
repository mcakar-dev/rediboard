package io.github.mcakardev.rediboard.config;

import io.swagger.v3.oas.models.OpenAPI;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OpenApiConfigTest {

    private static final String RUNTIME_VERSION = "0.1.1";
    private static final String EXPECTED_API_TITLE = "RediBoard API";
    private static final String EXPECTED_LICENSE_NAME = "MIT";

    @Mock
    private AppVersionProvider appVersionProvider;

    @Test
    void givenConfig_whenBeanCreated_thenInfoIsPopulatedWithRuntimeVersion() {
        Mockito.doReturn(RUNTIME_VERSION).when(appVersionProvider).getVersion();

        OpenAPI openApi = new OpenApiConfig(appVersionProvider).rediboardOpenApi();

        Assertions.assertThat(openApi.getInfo().getTitle()).isEqualTo(EXPECTED_API_TITLE);
        Assertions.assertThat(openApi.getInfo().getVersion()).isEqualTo(RUNTIME_VERSION);
        Assertions.assertThat(openApi.getInfo().getLicense().getName()).isEqualTo(EXPECTED_LICENSE_NAME);
    }
}
