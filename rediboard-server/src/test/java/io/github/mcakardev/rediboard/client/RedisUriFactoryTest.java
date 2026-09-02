package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.lettuce.core.RedisURI;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class RedisUriFactoryTest {

    @Test
    void givenInstanceWithPassword_whenBuild_thenUriIncludesPassword() {
        RedisInstanceProperties.Instance instance =
                new RedisInstanceProperties.Instance("Local Redis", "localhost", 6379, "secret", 2, true, false);

        RedisURI uri = RedisUriFactory.build(instance);

        Assertions.assertThat(uri.getHost()).isEqualTo("localhost");
        Assertions.assertThat(uri.getPort()).isEqualTo(6379);
        Assertions.assertThat(uri.getDatabase()).isEqualTo(2);
        Assertions.assertThat(uri.isSsl()).isTrue();
        Assertions.assertThat(uri.getPassword()).isEqualTo("secret".toCharArray());
    }

    @Test
    void givenInstanceWithoutPassword_whenBuild_thenUriHasNoPassword() {
        RedisInstanceProperties.Instance instance =
                new RedisInstanceProperties.Instance("Local Redis", "localhost", 6379, "", 0, false, false);

        RedisURI uri = RedisUriFactory.build(instance);

        Assertions.assertThat(uri.getPassword()).isNull();
    }
}
