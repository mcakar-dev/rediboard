package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.lettuce.core.RedisURI;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class RedisUriFactoryTest {

    @Test
    void givenTargetWithPassword_whenBuild_thenUriIncludesPassword() {
        ConnectionTarget target =
                new ConnectionTarget("Local Redis", "localhost", 6379, null, "secret", 2, true);

        RedisURI uri = RedisUriFactory.build(target);

        Assertions.assertThat(uri.getHost()).isEqualTo("localhost");
        Assertions.assertThat(uri.getPort()).isEqualTo(6379);
        Assertions.assertThat(uri.getDatabase()).isEqualTo(2);
        Assertions.assertThat(uri.isSsl()).isTrue();
        Assertions.assertThat(uri.getPassword()).isEqualTo("secret".toCharArray());
    }

    @Test
    void givenTargetWithoutPassword_whenBuild_thenUriHasNoPassword() {
        ConnectionTarget target =
                new ConnectionTarget("Local Redis", "localhost", 6379, null, StringUtils.EMPTY, 0, false);

        RedisURI uri = RedisUriFactory.build(target);

        Assertions.assertThat(uri.getPassword()).isNull();
    }

    @Test
    void givenTargetWithUsernameAndPassword_whenBuild_thenUriIncludesAuthentication() {
        ConnectionTarget target =
                new ConnectionTarget("ACL Redis", "localhost", 6379, "redis-user", "secret", 0, false);

        RedisURI uri = RedisUriFactory.build(target);

        Assertions.assertThat(uri.getCredentialsProvider()).isNotNull();
    }

    @Test
    void givenTargetWithUsernameOnly_whenBuild_thenUriIncludesAuthentication() {
        ConnectionTarget target =
                new ConnectionTarget("ACL Redis", "localhost", 6379, "redis-user", StringUtils.EMPTY, 0, false);

        RedisURI uri = RedisUriFactory.build(target);

        Assertions.assertThat(uri.getCredentialsProvider()).isNotNull();
    }

    @Test
    void givenAnyTarget_whenBuild_thenHandshakeTimeoutIsBounded() {
        ConnectionTarget target =
                new ConnectionTarget("Local Redis", "localhost", 6379, null, StringUtils.EMPTY, 0, false);

        RedisURI uri = RedisUriFactory.build(target);

        Assertions.assertThat(uri.getTimeout()).isEqualTo(RedisUriFactory.HANDSHAKE_TIMEOUT);
    }
}
