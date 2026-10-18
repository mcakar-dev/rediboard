package io.github.mcakardev.rediboard.model.domain;

import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class ConnectionTargetTest {

    private static final int DEFAULT_PORT = 6379;

    @Test
    void givenConnectionTargetWithPassword_whenToString_thenMasksPassword() {
        ConnectionTarget target =
                new ConnectionTarget("Prod", "redis.internal", DEFAULT_PORT, "admin", "s3cr3t", 2, true);

        Assertions.assertThat(target.toString())
                .isEqualTo(
                        "ConnectionTarget[name=Prod, host=redis.internal, port=6379, username=admin, password=<redacted>, database=2, ssl=true]")
                .doesNotContain("s3cr3t");
        Assertions.assertThat(target.identityKey()).isEqualTo("redis.internal:6379/2");
    }

    @Test
    void givenConnectionTargetWithBlankPassword_whenToString_thenShowsEmptyMask() {
        ConnectionTarget target = new ConnectionTarget(
                "Local", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);

        Assertions.assertThat(target.toString())
                .isEqualTo(
                        "ConnectionTarget[name=Local, host=localhost, port=6379, username=null, password=<empty>, database=0, ssl=false]");
        Assertions.assertThat(target.identityKey()).isEqualTo("localhost:6379/0");
    }
}
