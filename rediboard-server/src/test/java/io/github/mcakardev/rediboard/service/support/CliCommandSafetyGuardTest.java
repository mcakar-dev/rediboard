package io.github.mcakardev.rediboard.service.support;

import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.exception.CliDisabledException;
import io.github.mcakardev.rediboard.exception.DangerousCommandException;
import io.github.mcakardev.rediboard.model.enums.CliCommandRisk;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import io.github.mcakardev.rediboard.util.CliCommandTokenizer;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CliCommandSafetyGuardTest {

    @Test
    void givenBlockedCommandsAndSubcommands_whenVerifyStaticSafety_thenThrowsDangerousCommandException() {
        CliCommandSafetyGuard guard =
                new CliCommandSafetyGuard(createProperties(CliSafetyProperties.DEFAULT_ENABLED, false, Set.of()));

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

        Assertions.assertThatThrownBy(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("CONFIG GET maxmemory", false)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command CONFIG GET is blocked");

        for (String blocked : List.of(
                "SYNC",
                "PSYNC repl 1",
                "REPLCONF LISTENING-PORT 6379",
                "PFDEBUG GETREG k",
                "PFSELFTEST",
                "RESTORE-ASKING k 0 val",
                "MOVE k 1",
                "DUMP k",
                "PUBLISH ch msg",
                "SPUBLISH ch msg",
                "COPY k1 k2 DB 1",
                "CONFIG",
                "CONFIG HELP",
                "ACL LIST",
                "ACL GETUSER default",
                "ACL LOG",
                "ACL USERS",
                "ACL WHOAMI",
                "ACL DRYRUN default GET foo",
                "CLIENT LIST",
                "CLIENT INFO",
                "CLIENT UNBLOCK 1",
                "CLUSTER ADDSLOTSRANGE 0 100",
                "FUNCTION DUMP",
                "MEMORY",
                "MEMORY PURGE",
                "MEMORY MALLOC-STATS",
                "SLOWLOG GET 10",
                "SENTINEL FAILOVER mymaster",
                "SENTINEL REMOVE mymaster",
                "READONLY",
                "READWRITE",
                "ASKING",
                "XREAD COUNT 5 BLOCK 1000 STREAMS mystream $",
                "XREADGROUP GROUP mygroup block BLOCK 100 STREAMS mystream >")) {
            Assertions.assertThatThrownBy(() -> guard.verifyStaticSafety(
                            CliCommandTokenizer.parse(blocked, false)))
                    .isInstanceOf(DangerousCommandException.class)
                    .satisfies(ex -> Assertions.assertThat(((DangerousCommandException) ex).getCommandRisk()).isNull());
        }

        Assertions.assertThatCode(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("COPY k1 k2", false)))
                .doesNotThrowAnyException();
        Assertions.assertThatCode(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("COPY k1 db", false)))
                .doesNotThrowAnyException();

        Assertions.assertThatThrownBy(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("XREAD BLOCK 1000 STREAMS mystream $", false)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command XREAD with BLOCK option is not permitted");

        Assertions.assertThatCode(() -> guard.verifyStaticSafety(
                        CliCommandTokenizer.parse("XREAD COUNT 10 STREAMS mystream 0-0", false)))
                .doesNotThrowAnyException();

        for (String allowedStreamOrKey : List.of(
                "XREAD STREAMS block 0-0",
                "XREADGROUP GROUP block consumer STREAMS block >",
                "XREADGROUP GROUP mygroup block NOACK STREAMS mykey >",
                "XREADGROUP GROUP mygroup",
                "MEMORY USAGE mykey",
                "OBJECT ENCODING mykey",
                "GET block")) {
            Assertions.assertThatCode(() -> guard.verifyStaticSafety(
                            CliCommandTokenizer.parse(allowedStreamOrKey, false)))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void givenKeysAndFlushDbCommands_whenVerifyWarningAcknowledged_thenRequiresExplicitAcknowledgment() {
        CliCommandSafetyGuard guard =
                new CliCommandSafetyGuard(createProperties(CliSafetyProperties.DEFAULT_ENABLED, false, Set.of()));

        Assertions.assertThatThrownBy(() -> guard.verifyWarningAcknowledged(
                        CliCommandTokenizer.parse("KEYS user:*", false)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command KEYS blocks the single-threaded Redis event loop")
                .satisfies(ex -> Assertions.assertThat(((DangerousCommandException) ex).getCommandRisk())
                        .isEqualTo(CliCommandRisk.KEYS));

        Assertions.assertThatCode(() -> guard.verifyWarningAcknowledged(
                        CliCommandTokenizer.parse("KEYS user:*", true)))
                .doesNotThrowAnyException();

        Assertions.assertThatThrownBy(() -> guard.verifyWarningAcknowledged(
                        CliCommandTokenizer.parse("FLUSHDB", false)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command FLUSHDB permanently deletes all keys")
                .satisfies(ex -> Assertions.assertThat(((DangerousCommandException) ex).getCommandRisk())
                        .isEqualTo(CliCommandRisk.FLUSHDB));

        Assertions.assertThatCode(() -> guard.verifyWarningAcknowledged(
                        CliCommandTokenizer.parse("FLUSHDB", true)))
                .doesNotThrowAnyException();

        for (String expensiveCmd : List.of(
                "SMEMBERS myset",
                "ZUNION 1 myzset",
                "SINTER a b",
                "SUNION a b",
                "SDIFF a b",
                "ZINTER 2 a b",
                "ZDIFF 2 a b",
                "HGETALL myhash",
                "HKEYS myhash",
                "HVALS myhash",
                "LCS k1 k2",
                "SORT list",
                "SORT_RO list BY weight_*",
                "BITOP AND dst k1 k2",
                "COPY src dst",
                "PFMERGE dst s1 s2",
                "GEORADIUS sicily 15 37 200 km",
                "STRALGO LCS KEYS k1 k2",
                "LRANGE mylist 0 -1",
                "LRANGE mylist 0 1000",
                "ZRANGE myzset 0 -1",
                "ZREVRANGE myzset 0 -1 WITHSCORES",
                "ZRANGE myzset -inf +inf BYSCORE",
                "ZRANGE myzset - + BYLEX",
                "ZRANGE myzset 0 100 BYSCORE LIMIT 0 2000",
                "ZRANGE myzset -inf +inf BYSCORE LIMIT 0 -1",
                "ZRANGE myzset -inf +inf BYSCORE LIMIT 0 bad",
                "ZRANGEBYSCORE myzset -inf +inf",
                "ZREVRANGEBYSCORE myzset +inf -inf",
                "ZRANGEBYLEX myzset - +",
                "ZREVRANGEBYLEX myzset + -",
                "XRANGE mystream - +",
                "XREVRANGE mystream + -",
                "XRANGE mystream - + COUNT 2000",
                "SCAN 0 COUNT 5000",
                "SCAN 0 MATCH * COUNT 5000",
                "SCAN 0 COUNT 0",
                "HSCAN myhash 0 COUNT 5000",
                "HSCAN myhash 0 NOVALUES COUNT 9999999",
                "SSCAN myset 0 COUNT 5000",
                "ZSCAN myzset 0 COUNT 5000",
                "GETRANGE bigkey 0 -1",
                "SUBSTR bigkey 0 2000",
                "XREAD STREAMS mystream 0-0",
                "XREAD COUNT 5000 STREAMS mystream 0-0",
                "XREAD COUNT 10 COUNT 999999 STREAMS mystream 0-0",
                "XREAD COUNT STREAMS mystream 0-0",
                "XREAD COUNT",
                "XREADGROUP GROUP g c STREAMS mystream >",
                "SETRANGE bigkey 5000000 x",
                "SETBIT bigkey 10000000 1",
                "BITFIELD bigkey SET u8 10000000 1",
                "SRANDMEMBER myset 5000",
                "SRANDMEMBER myset -5",
                "HRANDFIELD myhash -1",
                "HRANDFIELD myhash 2000 WITHVALUES",
                "ZRANDMEMBER myzset 2000 WITHSCORES",
                "ZRANDMEMBER myzset -10",
                "MEMORY USAGE mykey SAMPLES 0",
                "MEMORY USAGE mykey SAMPLES 5000")) {
            Assertions.assertThatThrownBy(() -> guard.verifyWarningAcknowledged(
                            CliCommandTokenizer.parse(expensiveCmd, false)))
                    .isInstanceOf(DangerousCommandException.class)
                    .hasMessageContaining("acknowledgeWarning=true")
                    .satisfies(ex -> Assertions.assertThat(((DangerousCommandException) ex).getCommandRisk())
                            .isEqualTo(CliCommandRisk.EXPENSIVE));
            Assertions.assertThatCode(() -> guard.verifyWarningAcknowledged(
                            CliCommandTokenizer.parse(expensiveCmd, true)))
                    .doesNotThrowAnyException();
        }

        for (String safeOrBoundedCmd : List.of(
                "GET user:1",
                "HSET myhash field1 value1",
                "LRANGE mylist 0",
                "LRANGE mylist 0 99",
                "LRANGE mylist -10 -1",
                "LRANGE mylist 10 5",
                "LRANGE mylist foo 10",
                "LRANGE mylist \"\" 10",
                "GETRANGE smallkey 0 63",
                "XREAD COUNT 10 STREAMS mystream 0-0",
                "XREADGROUP GROUP g c COUNT 10 STREAMS mystream >",
                "XREAD NOACK",
                "SETRANGE",
                "SETRANGE k notanumber v",
                "SETRANGE k 1024 v",
                "SETBIT k 1024 1",
                "SCAN 0 COUNT",
                "ZRANGE myzset 0 49 REV",
                "ZRANGE myzset -inf +inf BYSCORE LIMIT 0 100",
                "ZRANGEBYSCORE myzset 0 100 LIMIT 0 50",
                "XRANGE mystream",
                "XRANGE mystream - + COUNT 100",
                "XREVRANGE mystream + - COUNT 50",
                "SCAN 0",
                "SCAN 0 MATCH count",
                "SCAN 0 COUNT 100",
                "SCAN 0 COUNT bad",
                "HSCAN myhash 0 MATCH foo COUNT 50",
                "HSCAN myhash 0 NOVALUES COUNT 50",
                "SRANDMEMBER myset",
                "SRANDMEMBER myset 10",
                "HRANDFIELD myhash 5 WITHVALUES",
                "ZRANDMEMBER myzset 10 WITHSCORES",
                "MEMORY USAGE mykey",
                "MEMORY USAGE mykey SAMPLES 5")) {
            Assertions.assertThatCode(() -> guard.verifyWarningAcknowledged(
                            CliCommandTokenizer.parse(safeOrBoundedCmd, false)))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void givenAllowlistModeAndReadOnlyChecks_whenEvaluated_thenEnforcesAllowlistAndReadOnlyClassification() {
        CliCommandSafetyGuard allowlistGuard =
                new CliCommandSafetyGuard(
                        createProperties(
                                CliSafetyProperties.DEFAULT_ENABLED,
                                true,
                                Set.of("GET", "PING", "MEMORY USAGE")));

        Assertions.assertThatCode(() -> allowlistGuard.verifyStaticSafety(
                        CliCommandTokenizer.parse("GET key:1", false)))
                .doesNotThrowAnyException();

        Assertions.assertThatCode(() -> allowlistGuard.verifyStaticSafety(
                        CliCommandTokenizer.parse("MEMORY USAGE key:1", false)))
                .doesNotThrowAnyException();

        Assertions.assertThatThrownBy(() -> allowlistGuard.verifyStaticSafety(
                        CliCommandTokenizer.parse("MEMORY HELP", false)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining(
                        "Command MEMORY HELP is not permitted while strict CLI allowlist mode is enabled");

        Assertions.assertThatThrownBy(() -> allowlistGuard.verifyStaticSafety(
                        CliCommandTokenizer.parse("SET key:1 val", false)))
                .isInstanceOf(DangerousCommandException.class)
                .hasMessageContaining("Command SET is not permitted while strict CLI allowlist mode is enabled");

        CliCommandSafetyGuard standardGuard =
                new CliCommandSafetyGuard(createProperties(CliSafetyProperties.DEFAULT_ENABLED, false, Set.of()));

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

        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("MEMORY USAGE k", false), null))
                .isTrue();
        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("MEMORY PURGE", false), null))
                .isFalse();
        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("MEMORY", false), Set.of("MEMORY")))
                .isFalse();
        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("MEMORY PURGE", false), Set.of("MEMORY")))
                .isFalse();
        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("OBJECT ENCODING k", false), Set.of()))
                .isTrue();
        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("XINFO STREAM s", false), null))
                .isTrue();
        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("PUBSUB CHANNELS", false), null))
                .isTrue();
        Assertions.assertThat(standardGuard.isReadOnlyCommand(
                        CliCommandTokenizer.parse("COMMAND LIST", false), null))
                .isTrue();
    }

    @Test
    void givenDisabledCliProperties_whenVerifyCliEnabled_thenThrowsCliDisabledException() {
        CliCommandSafetyGuard enabledGuard =
                new CliCommandSafetyGuard(createProperties(CliSafetyProperties.DEFAULT_ENABLED, false, Set.of()));
        Assertions.assertThatCode(enabledGuard::verifyCliEnabled).doesNotThrowAnyException();

        CliCommandSafetyGuard disabledGuard =
                new CliCommandSafetyGuard(createProperties(false, false, Set.of()));
        Assertions.assertThatThrownBy(disabledGuard::verifyCliEnabled)
                .isInstanceOf(CliDisabledException.class)
                .hasMessageContaining("CLI console is disabled by server configuration")
                .satisfies(ex -> {
                    CliDisabledException disabledEx = (CliDisabledException) ex;
                    Assertions.assertThat(disabledEx.getErrorCode()).isEqualTo(ErrorCode.CLI_DISABLED);
                    Assertions.assertThat(disabledEx.getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                });
    }

    private static CliSafetyProperties createProperties(
            boolean cliEnabled, boolean allowlistEnabled, Set<String> allowedCommands) {
        return new CliSafetyProperties(
                cliEnabled,
                allowlistEnabled,
                allowedCommands,
                CliSafetyProperties.DEFAULT_MAX_CONCURRENT,
                CliSafetyProperties.DEFAULT_MAX_REQUESTS_PER_WINDOW,
                CliSafetyProperties.DEFAULT_RATE_WINDOW);
    }
}
