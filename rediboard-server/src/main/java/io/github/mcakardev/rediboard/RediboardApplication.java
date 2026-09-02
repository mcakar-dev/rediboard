package io.github.mcakardev.rediboard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RediboardApplication {

    public static void main(String[] args) {
        SpringApplication.run(RediboardApplication.class, args);
    }
}
