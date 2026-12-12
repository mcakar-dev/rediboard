package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.config.AppVersionProvider;
import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.model.domain.SystemConfig;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class SystemConfigServiceImplTest {

    private static final String TEST_VERSION = "0.1.1";

    @Mock
    private AppVersionProvider appVersionProvider;

    @Test
    void givenCliEnabledAndDisabledProperties_whenGetConfig_thenReturnsExpectedSystemConfig() {
        Mockito.doReturn(TEST_VERSION).when(appVersionProvider).getVersion();

        SystemConfigServiceImpl enabledService =
                new SystemConfigServiceImpl(createProperties(true), appVersionProvider);
        StepVerifier.create(enabledService.getConfig())
                .assertNext(config ->
                        Assertions.assertThat(config).isEqualTo(new SystemConfig(true, TEST_VERSION)))
                .verifyComplete();

        SystemConfigServiceImpl disabledService =
                new SystemConfigServiceImpl(createProperties(false), appVersionProvider);
        StepVerifier.create(disabledService.getConfig())
                .assertNext(config ->
                        Assertions.assertThat(config).isEqualTo(new SystemConfig(false, TEST_VERSION)))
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
