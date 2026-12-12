package io.github.mcakardev.rediboard;

import io.github.mcakardev.rediboard.config.AppVersionProvider;
import io.github.mcakardev.rediboard.model.domain.SystemConfig;
import io.github.mcakardev.rediboard.service.SystemConfigService;
import io.swagger.v3.oas.models.OpenAPI;
import java.time.Duration;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
    "spring.r2dbc.url=r2dbc:h2:mem:///testdb;DB_CLOSE_DELAY=-1"
})
class RediboardApplicationTests {

    private static final Duration CONTEXT_BLOCK_TIMEOUT = Duration.ofSeconds(10);

    private final SystemConfigService systemConfigService;
    private final OpenAPI openApi;

    @Autowired
    RediboardApplicationTests(SystemConfigService systemConfigService, OpenAPI openApi) {
        this.systemConfigService = systemConfigService;
        this.openApi = openApi;
    }

    @Test
    void givenApplicationContext_whenStartup_thenContextLoadsWithSingleSourceOfTruthVersion() {
        SystemConfig config = systemConfigService.getConfig().block(CONTEXT_BLOCK_TIMEOUT);

        Assertions.assertThat(config).isNotNull();
        Assertions.assertThat(config.version())
                .isNotBlank()
                .isNotEqualTo(AppVersionProvider.FALLBACK_VERSION);
        Assertions.assertThat(openApi.getInfo().getVersion()).isEqualTo(config.version());
    }
}
