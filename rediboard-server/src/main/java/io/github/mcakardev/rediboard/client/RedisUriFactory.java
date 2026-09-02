package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.lettuce.core.RedisURI;
import org.springframework.util.StringUtils;

public final class RedisUriFactory {

    private RedisUriFactory() {}

    public static RedisURI build(RedisInstanceProperties.Instance instance) {
        RedisURI.Builder builder = RedisURI.builder()
                .withHost(instance.host())
                .withPort(instance.port())
                .withDatabase(instance.database())
                .withSsl(instance.ssl());
        if (StringUtils.hasText(instance.password())) {
            builder.withPassword(instance.password().toCharArray());
        }
        return builder.build();
    }
}
