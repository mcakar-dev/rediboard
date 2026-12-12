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
        Assertions.assertThat(target.connectionPoolKey())
                .isEqualTo("redis.internal:6379/2|ssl=true|user=admin")
                .doesNotContain("s3cr3t");
        Assertions.assertThat(target.serverCacheKey())
                .isEqualTo("redis.internal:6379|ssl=true|user=admin")
                .doesNotContain("s3cr3t");
    }

    @Test
    void givenConnectionTargetWithBlankPassword_whenToString_thenShowsEmptyMask() {
        ConnectionTarget target = new ConnectionTarget(
                "Local", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);

        Assertions.assertThat(target.toString())
                .isEqualTo(
                        "ConnectionTarget[name=Local, host=localhost, port=6379, username=null, password=<empty>, database=0, ssl=false]");
        Assertions.assertThat(target.identityKey()).isEqualTo("localhost:6379/0");
        Assertions.assertThat(target.connectionPoolKey()).isEqualTo("localhost:6379/0|ssl=false|user=");
        Assertions.assertThat(target.serverCacheKey()).isEqualTo("localhost:6379|ssl=false|user=");
    }

    @Test
    void givenValidDatabaseIndex_whenWithDatabase_thenReturnsNewTargetScopedToDatabase() {
        ConnectionTarget original =
                new ConnectionTarget("Local", "localhost", DEFAULT_PORT, "user", "pass", 0, true);
        ConnectionTarget expected =
                new ConnectionTarget("Local", "localhost", DEFAULT_PORT, "user", "pass", 15, true);

        ConnectionTarget scoped = original.withDatabase(15);

        Assertions.assertThat(scoped).usingRecursiveComparison().isEqualTo(expected);
        Assertions.assertThat(scoped.identityKey()).isEqualTo("localhost:6379/15");
        Assertions.assertThat(original.database()).isZero();
    }

    @Test
    void givenSameDatabaseIndex_whenWithDatabase_thenReturnsCurrentTarget() {
        ConnectionTarget original =
                new ConnectionTarget("Local", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 3, false);

        ConnectionTarget scoped = original.withDatabase(3);

        Assertions.assertThat(scoped).isSameAs(original);
    }

    @Test
    void givenNegativeDatabaseIndex_whenWithDatabase_thenThrowsIllegalArgumentException() {
        ConnectionTarget target =
                new ConnectionTarget("Local", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);

        Assertions.assertThatThrownBy(() -> target.withDatabase(-1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Database index must be between 0 and 15");
    }

    @Test
    void givenDatabaseIndexAboveMax_whenWithDatabase_thenThrowsIllegalArgumentException() {
        ConnectionTarget target =
                new ConnectionTarget("Local", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);

        Assertions.assertThatThrownBy(() -> target.withDatabase(16))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Database index must be between 0 and 15");
    }

    @Test
    void givenOutOfRangeDatabaseIndex_whenConstructedDirectly_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> new ConnectionTarget(
                        "Local", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, -1, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Database index must be between 0 and 15");
        Assertions.assertThatThrownBy(() -> new ConnectionTarget(
                        "Local", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 16, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Database index must be between 0 and 15");
    }
}
