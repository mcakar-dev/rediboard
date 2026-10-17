package io.github.mcakardev.rediboard.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String API_TITLE = "RediBoard API";
    private static final String API_DESCRIPTION =
            "REST and WebSocket API for RediBoard — Redis management and monitoring.";
    private static final String API_VERSION = "0.1.0";
    private static final String LICENSE_NAME = "MIT";

    @Bean
    public OpenAPI rediboardOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title(API_TITLE)
                        .description(API_DESCRIPTION)
                        .version(API_VERSION)
                        .license(new License().name(LICENSE_NAME)));
    }
}
