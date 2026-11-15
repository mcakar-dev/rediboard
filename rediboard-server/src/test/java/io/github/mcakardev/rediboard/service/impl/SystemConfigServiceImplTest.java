package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.model.domain.SystemConfig;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

class SystemConfigServiceImplTest {

    @Test
    void givenCliEnabledAndDisabledProperties_whenGetConfig_thenReturnsExpectedSystemConfig() {
        SystemConfigServiceImpl enabledService = new SystemConfigServiceImpl(createProperties(true));
        StepVerifier.create(enabledService.getConfig())
                .assertNext(config -> Assertions.assertThat(config).isEqualTo(new SystemConfig(true)))
                .verifyComplete();

        SystemConfigServiceImpl disabledService = new SystemConfigServiceImpl(createProperties(false));
        StepVerifier.create(disabledService.getConfig())
                .assertNext(config -> Assertions.assertThat(config).isEqualTo(new SystemConfig(false)))
                .verifyComplete();
    }

    private static CliSafetyProperties createProperties(boolean cliEnabled) {
        return new CliSafetyProperties(
                cliEnabled,
                false,
                Set.of(),
                CliSafetyProperties.DEFAULT_MAX_CONCURRENT,
                CliSafetyProperties.DEFAULT_MAX_REQUESTS_PER_WINDOW,
                CliSafetyProperties.DEFAULT_RATE_WINDOW);
    }
}
