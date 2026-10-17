package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.lettuce.core.RedisURI;
import org.apache.commons.lang3.StringUtils;
import java.time.Duration;

public final class RedisUriFactory {

    static final Duration HANDSHAKE_TIMEOUT = Duration.ofSeconds(5);

    private RedisUriFactory() {}

    public static RedisURI build(RedisInstanceProperties.Instance instance) {
        RedisURI.Builder builder = RedisURI.builder()
                .withHost(instance.host())
                .withPort(instance.port())
                .withDatabase(instance.database())
                .withSsl(instance.ssl())
                .withTimeout(HANDSHAKE_TIMEOUT);
        if (!StringUtils.isBlank(instance.username())) {
            char[] passwordChars = !StringUtils.isBlank(instance.password())
                    ? instance.password().toCharArray()
                    : new char[0];
            builder.withAuthentication(instance.username(), passwordChars);
        } else if (!StringUtils.isBlank(instance.password())) {
            builder.withPassword(instance.password().toCharArray());
        }
        return builder.build();
    }
}
