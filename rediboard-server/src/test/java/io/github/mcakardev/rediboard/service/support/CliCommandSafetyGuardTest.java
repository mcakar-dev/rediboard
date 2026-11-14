package io.github.mcakardev.rediboard.service.support;

import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.exception.DangerousCommandException;
import io.github.mcakardev.rediboard.util.CliCommandTokenizer;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class CliCommandSafetyGuardTest {

    @Test
    void givenBlockedCommandsAndSubcommands_whenVerifyStaticSafety_thenThrowsDangerousCommandException() {
        CliCommandSafetyGuard guard =
                new CliCommandSafetyGuard(new CliSafetyProperties(false, Set.of()));

        Assertions.assertThatThrownBy(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("FLUSHALL", true)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command FLUSHALL is blocked");

        Assertions.assertThatThrownBy(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("SHUTDOWN NOSAVE", true)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command SHUTDOWN is blocked");

        Assertions.assertThatThrownBy(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("CONFIG SET maxmemory 100mb", true)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command CONFIG SET is blocked");

        Assertions.assertThatCode(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("CONFIG GET maxmemory", false)))
                .doesNotThrowAnyException();

        Assertions.assertThatCode(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("CONFIG", false)))
                .doesNotThrowAnyException();

        Assertions.assertThatThrownBy(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("XREAD BLOCK 1000 STREAMS mystream $", false)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command XREAD with BLOCK option is not permitted");

        Assertions.assertThatCode(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("XREAD COUNT 10 STREAMS mystream 0-0", false)))
                .doesNotThrowAnyException();
    }

    @Test
    void givenKeysAndFlushDbCommands_whenVerifyWarningAcknowledged_thenRequiresExplicitAcknowledgment() {
        CliCommandSafetyGuard guard =
                new CliCommandSafetyGuard(new CliSafetyProperties(false, Set.of()));

        Assertions.assertThatThrownBy(() -> guard.verifyWarningAcknowledged(
                        CliCommandTokenizer.parse("KEYS user:*", false)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command KEYS blocks the single-threaded Redis event loop");

        Assertions.assertThatCode(() -> guard.verifyWarningAcknowledged(
                        CliCommandTokenizer.parse("KEYS user:*", true)))
                .doesNotThrowAnyException();

        Assertions.assertThatThrownBy(() -> guard.verifyWarningAcknowledged(
                        CliCommandTokenizer.parse("FLUSHDB", false)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command FLUSHDB permanently deletes all keys");

        Assertions.assertThatCode(() -> guard.verifyWarningAcknowledged(
                        CliCommandTokenizer.parse("FLUSHDB", true)))
                .doesNotThrowAnyException();

        Assertions.assertThatCode(() -> guard.verifyWarningAcknowledged(
                        CliCommandTokenizer.parse("GET user:1", false)))
                .doesNotThrowAnyException();
    }

    @Test
    void givenAllowlistModeAndReadOnlyChecks_whenEvaluated_thenEnforcesAllowlistAndReadOnlyClassification() {
        CliCommandSafetyGuard allowlistGuard =
                new CliCommandSafetyGuard(new CliSafetyProperties(true, Set.of("GET", "PING")));

        Assertions.assertThatCode(() -> allowlistGuard.verifyStaticSafety(
                        CliCommandTokenizer.parse("GET key:1", false)))
                .doesNotThrowAnyException();

        Assertions.assertThatThrownBy(() -> allowlistGuard.verifyStaticSafety(
                        CliCommandTokenizer.parse("SET key:1 val", false)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command SET is not permitted while strict CLI allowlist mode is enabled");

        CliCommandSafetyGuard standardGuard =
                new CliCommandSafetyGuard(new CliSafetyProperties(false, Set.of()));

        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("SET key:1 val", false), Set.of("GET")))
                .isFalse();

        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("FLUSHDB", true), Set.of("FLUSHDB")))
                .isFalse();

        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("GET key:1", false), Set.of("GET")))
                .isTrue();

        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("GET key:1", false), null))
                .isTrue();

        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("GET key:1", false), Set.of()))
                .isTrue();
    }
}
