package io.github.mcakardev.rediboard.config;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "redis")
public record RedisInstanceProperties(@NotEmpty Map<String, @Valid Instance> instances) {

    public record Instance(
            @NotBlank String name,
            @NotBlank String host,
            @Min(1) @Max(65535) int port,
            String username,
            String password,
            @Min(0) @Max(15) int database,
            boolean ssl,
            boolean readOnly) {

        private static final String TO_STRING_TEMPLATE =
                "Instance[name=%s, host=%s, port=%d, username=%s, password=%s, database=%d, ssl=%s, readOnly=%s]";

        @Override
        public String toString() {
            return TO_STRING_TEMPLATE.formatted(
                    name, host, port, username, ConnectionTarget.maskPassword(password), database, ssl, readOnly);
        }

        /**
         * Identifies an instance for connection/status caching and ID generation. Startup validation
         * rejects entries sharing the same key, so credentials and SSL are deliberately excluded.
         */
        public String identityKey() {
            return toConnectionTarget().identityKey();
        }

        public ConnectionTarget toConnectionTarget() {
            return new ConnectionTarget(name, host, port, username, password, database, ssl);
        }

        public ConnectionTarget toConnectionTarget(int targetDatabase) {
            return toConnectionTarget().withDatabase(targetDatabase);
        }
    }
}
