package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.lettuce.core.RedisURI;
import java.time.Duration;
import org.apache.commons.lang3.StringUtils;

public final class RedisUriFactory {

    static final Duration HANDSHAKE_TIMEOUT = Duration.ofSeconds(5);

    private RedisUriFactory() {}

    public static RedisURI build(ConnectionTarget target) {
        RedisURI.Builder builder = RedisURI.builder()
                .withHost(target.host())
                .withPort(target.port())
                .withDatabase(target.database())
                .withSsl(target.ssl())
                .withTimeout(HANDSHAKE_TIMEOUT);
        if (!StringUtils.isBlank(target.username())) {
            char[] passwordChars = !StringUtils.isBlank(target.password())
                    ? target.password().toCharArray()
                    : new char[0];
            builder.withAuthentication(target.username(), passwordChars);
        } else if (!StringUtils.isBlank(target.password())) {
            builder.withPassword(target.password().toCharArray());
        }
        return builder.build();
    }
}
