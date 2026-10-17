package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisInstanceProperties;
import io.lettuce.core.RedisURI;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class RedisUriFactoryTest {

    @Test
    void givenInstanceWithPassword_whenBuild_thenUriIncludesPassword() {
        RedisInstanceProperties.Instance instance =
                new RedisInstanceProperties.Instance("Local Redis", "localhost", 6379, null, "secret", 2, true, false);

        RedisURI uri = RedisUriFactory.build(instance);

        Assertions.assertThat(uri.getHost()).isEqualTo("localhost");
        Assertions.assertThat(uri.getPort()).isEqualTo(6379);
        Assertions.assertThat(uri.getDatabase()).isEqualTo(2);
        Assertions.assertThat(uri.isSsl()).isTrue();
        Assertions.assertThat(uri.getPassword()).isEqualTo("secret".toCharArray());
    }

    @Test
    void givenInstanceWithoutPassword_whenBuild_thenUriHasNoPassword() {
        RedisInstanceProperties.Instance instance = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", 6379, null, StringUtils.EMPTY, 0, false, false);

        RedisURI uri = RedisUriFactory.build(instance);

        Assertions.assertThat(uri.getPassword()).isNull();
    }

    @Test
    void givenInstanceWithUsernameAndPassword_whenBuild_thenUriIncludesAuthentication() {
        RedisInstanceProperties.Instance instance = new RedisInstanceProperties.Instance(
                "ACL Redis", "localhost", 6379, "redis-user", "secret", 0, false, false);

        RedisURI uri = RedisUriFactory.build(instance);

        Assertions.assertThat(uri.getCredentialsProvider()).isNotNull();
    }

    @Test
    void givenInstanceWithUsernameOnly_whenBuild_thenUriIncludesAuthentication() {
        RedisInstanceProperties.Instance instance = new RedisInstanceProperties.Instance(
                "ACL Redis", "localhost", 6379, "redis-user", StringUtils.EMPTY, 0, false, false);

        RedisURI uri = RedisUriFactory.build(instance);

        Assertions.assertThat(uri.getCredentialsProvider()).isNotNull();
    }

    @Test
    void givenAnyInstance_whenBuild_thenHandshakeTimeoutIsBounded() {
        RedisInstanceProperties.Instance instance = new RedisInstanceProperties.Instance(
                "Local Redis", "localhost", 6379, null, StringUtils.EMPTY, 0, false, false);

        RedisURI uri = RedisUriFactory.build(instance);

        Assertions.assertThat(uri.getTimeout()).isEqualTo(RedisUriFactory.HANDSHAKE_TIMEOUT);
    }
}
