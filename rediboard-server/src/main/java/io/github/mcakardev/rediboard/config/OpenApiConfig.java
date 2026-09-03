package io.github.mcakardev.rediboard.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI rediboardOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("RediBoard API")
                        .description("REST and WebSocket API for RediBoard — Redis management and monitoring.")
                        .version("0.1.0")
                        .license(new License().name("MIT")));
    }
}
