package io.github.mcakardev.rediboard.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "redis")
public record RedisInstanceProperties(@NotEmpty Map<String, @Valid Instance> instances) {

    public record Instance(
            @NotBlank String name,
            @NotBlank String host,
            @Min(1) @Max(65535) int port,
            String password,
            int database,
            boolean ssl,
            boolean readOnly) {

        @Override
        public String toString() {
            return "Instance[name=%s, host=%s, port=%d, password=%s, database=%d, ssl=%s, readOnly=%s]"
                    .formatted(name, host, port, maskPassword(password), database, ssl, readOnly);
        }

        public String identityKey() {
            return "%s:%d/%d".formatted(host, port, database);
        }

        private static String maskPassword(String password) {
            return password == null || password.isEmpty() ? "<empty>" : "<redacted>";
        }
    }
}
