package io.github.mcakardev.rediboard.config;

import org.apache.commons.lang3.StringUtils;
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
            String username,
            String password,
            @Min(0) int database,
            boolean ssl,
            boolean readOnly) {

        private static final String TO_STRING_TEMPLATE =
                "Instance[name=%s, host=%s, port=%d, username=%s, password=%s, database=%d, ssl=%s, readOnly=%s]";
        private static final String IDENTITY_KEY_TEMPLATE = "%s:%d/%d";
        private static final String EMPTY_PASSWORD_MASK = "<empty>";
        private static final String REDACTED_PASSWORD_MASK = "<redacted>";

        @Override
        public String toString() {
            return TO_STRING_TEMPLATE.formatted(
                    name, host, port, username, maskPassword(password), database, ssl, readOnly);
        }

        /**
         * Identifies an instance for connection/status caching and ID generation. Startup validation
         * rejects entries sharing the same key, so credentials and SSL are deliberately excluded.
         */
        public String identityKey() {
            return IDENTITY_KEY_TEMPLATE.formatted(host, port, database);
        }

        private static String maskPassword(String password) {
            return StringUtils.isBlank(password) ? EMPTY_PASSWORD_MASK : REDACTED_PASSWORD_MASK;
        }
    }
}
