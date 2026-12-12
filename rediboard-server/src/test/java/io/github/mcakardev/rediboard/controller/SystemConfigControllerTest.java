package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.exception.GlobalExceptionHandler;
import io.github.mcakardev.rediboard.mapper.SystemConfigMapperImpl;
import io.github.mcakardev.rediboard.model.domain.SystemConfig;
import io.github.mcakardev.rediboard.service.SystemConfigService;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(controllers = SystemConfigController.class)
@Import({SystemConfigMapperImpl.class, GlobalExceptionHandler.class})
class SystemConfigControllerTest {

    private static final String CONFIG_URI = "/api/config";
    private static final String TEST_VERSION = "0.1.1";

    @Autowired
    private WebTestClient webTestClient;

    @MockitoBean
    private SystemConfigService systemConfigService;

    @Test
    void givenCliEnabledAndDisabledConfigs_whenGetConfig_thenReturnsExpectedCliEnabledFlagAndVersion() {
        Mockito.doReturn(Mono.just(new SystemConfig(true, TEST_VERSION)))
                .when(systemConfigService)
                .getConfig();

        webTestClient
                .get()
                .uri(CONFIG_URI)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.cliEnabled")
                .isEqualTo(true)
                .jsonPath("$.version")
                .isEqualTo(TEST_VERSION);

        Mockito.doReturn(Mono.just(new SystemConfig(false, TEST_VERSION)))
                .when(systemConfigService)
                .getConfig();

        webTestClient
                .get()
                .uri(CONFIG_URI)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.cliEnabled")
                .isEqualTo(false)
                .jsonPath("$.version")
                .isEqualTo(TEST_VERSION);

        Assertions.assertThat(new SystemConfigMapperImpl().toResponse(null)).isNull();
    }
}
