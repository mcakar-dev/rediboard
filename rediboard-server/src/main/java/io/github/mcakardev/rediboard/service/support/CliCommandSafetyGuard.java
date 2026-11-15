package io.github.mcakardev.rediboard.service.support;

import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.exception.CliDisabledException;
import io.github.mcakardev.rediboard.exception.DangerousCommandException;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import io.github.mcakardev.rediboard.model.enums.CliCommandRisk;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CliCommandSafetyGuard {

    private static final Set<String> ALWAYS_BLOCKED_COMMANDS = Set.of(
            "FLUSHALL", "SHUTDOWN", "DEBUG", "MONITOR", "REPLICAOF", "SLAVEOF", "SWAPDB",
            "BGSAVE", "BGREWRITEAOF", "SAVE", "MIGRATE", "RESTORE", "FAILOVER", "LATENCY",
            "SELECT", "AUTH", "HELLO", "QUIT", "RESET", "READONLY", "READWRITE", "ASKING",
            "SUBSCRIBE", "PSUBSCRIBE", "SSUBSCRIBE", "UNSUBSCRIBE", "PUNSUBSCRIBE", "SUNSUBSCRIBE",
            "MULTI", "EXEC", "DISCARD", "WATCH", "UNWATCH",
            "BLPOP", "BRPOP", "BRPOPLPUSH", "BLMOVE", "BLMPOP", "BZPOPMIN", "BZPOPMAX", "BZMPOP",
            "WAIT", "WAITAOF", "EVAL", "EVALSHA", "EVAL_RO", "EVALSHA_RO", "FCALL", "FCALL_RO",
            "SYNC", "PSYNC", "REPLCONF", "PFDEBUG", "PFSELFTEST");

    private static final Map<String, Set<String>> BLOCKED_SUBCOMMANDS = Map.of(
            "CONFIG", Set.of("GET", "SET", "REWRITE", "RESETSTAT"),
            "CLIENT", Set.of(
                    "LIST", "INFO", "UNBLOCK", "KILL", "PAUSE", "UNPAUSE", "REPLY",
                    "TRACKING", "SETNAME", "SETINFO", "NO-EVICT", "NO-TOUCH", "CACHING"),
            "CLUSTER", Set.of(
                    "FAILOVER", "RESET", "ADDSLOTS", "DELSLOTS", "FLUSHSLOTS", "FORGET",
                    "MEET", "REPLICATE", "SETSLOT", "SAVECONFIG", "BUMPCONFIGEPOCH"),
            "SCRIPT", Set.of("FLUSH", "KILL", "LOAD", "DEBUG"),
            "FUNCTION", Set.of("FLUSH", "KILL", "DELETE", "LOAD", "RESTORE"),
            "MODULE", Set.of("LOAD", "UNLOAD", "LOADEX"),
            "ACL", Set.of(
                    "LIST", "GETUSER", "LOG", "USERS", "WHOAMI", "DRYRUN",
                    "SETUSER", "DELUSER", "LOAD", "SAVE"),
            "SLOWLOG", Set.of("GET", "RESET"));

    public static final Set<String> CONTAINER_COMMANDS = Set.of(
            "MEMORY", "OBJECT", "XINFO", "PUBSUB", "COMMAND", "CONFIG", "CLIENT",
            "CLUSTER", "SCRIPT", "FUNCTION", "MODULE", "ACL", "SLOWLOG");

    private static final Set<String> BLOCKING_STREAM_COMMANDS = Set.of("XREAD", "XREADGROUP");
    private static final String BLOCK_ARGUMENT = "BLOCK";
    private static final String OPT_STREAMS = "STREAMS";
    private static final String OPT_COUNT = "COUNT";
    private static final String OPT_GROUP = "GROUP";
    private static final int COUNT_OPTION_TOKENS = 2;
    private static final int GROUP_OPTION_TOKENS = 3;
    private static final String SUBCOMMAND_DELIMITER = " ";

    private static final String CMD_KEYS = "KEYS";
    private static final String CMD_FLUSHDB = "FLUSHDB";
    private static final String CMD_ZRANGE = "ZRANGE";
    private static final String CMD_SCAN = "SCAN";
    private static final String CMD_MEMORY = "MEMORY";
    private static final String SUBCMD_USAGE = "USAGE";
    private static final String OPT_BYSCORE = "BYSCORE";
    private static final String OPT_BYLEX = "BYLEX";
    private static final String OPT_LIMIT = "LIMIT";
    private static final String OPT_SAMPLES = "SAMPLES";
    private static final Set<String> EXPENSIVE_ON_COMMANDS = Set.of(
            "SMEMBERS", "SINTER", "SUNION", "SDIFF", "SINTERSTORE", "SUNIONSTORE", "SDIFFSTORE",
            "ZUNION", "ZINTER", "ZDIFF", "ZUNIONSTORE", "ZINTERSTORE", "ZDIFFSTORE",
            "HGETALL", "HKEYS", "HVALS", "LCS", "SORT", "SORT_RO");
    private static final Set<String> INDEX_RANGE_COMMANDS = Set.of("LRANGE", "ZRANGE", "ZREVRANGE");
    private static final Set<String> SCORE_OR_LEX_RANGE_COMMANDS = Set.of(
            "ZRANGEBYSCORE", "ZREVRANGEBYSCORE", "ZRANGEBYLEX", "ZREVRANGEBYLEX");
    private static final Set<String> STREAM_RANGE_COMMANDS = Set.of("XRANGE", "XREVRANGE");
    private static final Set<String> CURSOR_SCAN_COMMANDS = Set.of("SCAN", "HSCAN", "SSCAN", "ZSCAN");
    private static final Set<String> RANDOM_SAMPLE_COMMANDS = Set.of("SRANDMEMBER", "HRANDFIELD", "ZRANDMEMBER");
    private static final long MAX_SAFE_RANGE_SPAN = 1_000L;
    private static final long MIN_ZERO_COUNT = 0L;
    private static final long MIN_POSITIVE_COUNT = 1L;
    private static final int MIN_RANGE_ARGUMENT_COUNT = 3;
    private static final int RANGE_START_INDEX = 1;
    private static final int RANGE_STOP_INDEX = 2;
    private static final int LIMIT_COUNT_OFFSET = 2;
    private static final int OPTION_VALUE_OFFSET = 1;
    private static final int OPTION_PAIR_STEP = 2;
    private static final int SCAN_CURSOR_OPTION_START_INDEX = 1;
    private static final int COLLECTION_SCAN_OPTION_START_INDEX = 2;
    private static final int RANDOM_COUNT_INDEX = 1;
    private static final int MEMORY_SAMPLES_START_INDEX = 2;

    public static final Set<String> BASELINE_READONLY_COMMANDS = Set.of(
            "PING", "ECHO", "DBSIZE", "TIME", "INFO", "SCAN", "TYPE", "TTL", "PTTL",
            "EXPIRETIME", "PEXPIRETIME", "EXISTS", "DUMP",
            "OBJECT ENCODING", "OBJECT FREQ", "OBJECT IDLETIME", "OBJECT REFCOUNT", "OBJECT HELP",
            "MEMORY USAGE", "MEMORY STATS", "MEMORY DOCTOR", "MEMORY MALLOC-STATS", "MEMORY HELP",
            "COMMAND COUNT", "COMMAND DOCS", "COMMAND GETKEYS", "COMMAND GETKEYSANDFLAGS",
            "COMMAND INFO", "COMMAND LIST", "COMMAND HELP",
            "GET", "MGET", "STRLEN", "GETRANGE", "SUBSTR", "GETBIT", "BITCOUNT", "BITPOS",
            "LCS", "HGET", "HMGET", "HGETALL", "HKEYS", "HVALS", "HLEN", "HEXISTS",
            "HRANDFIELD", "HSCAN", "HSTRLEN", "LLEN", "LRANGE", "LINDEX", "LPOS", "SCARD",
            "SMEMBERS", "SISMEMBER", "SMISMEMBER", "SRANDMEMBER", "SDIFF", "SINTER",
            "SINTERCARD", "SUNION", "SSCAN", "ZCARD", "ZRANGE", "ZREVRANGE", "ZRANGEBYSCORE",
            "ZREVRANGEBYSCORE", "ZRANGEBYLEX", "ZREVRANGEBYLEX", "ZSCORE", "ZMSCORE", "ZRANK",
            "ZREVRANK", "ZCOUNT", "ZLEXCOUNT", "ZRANDMEMBER", "ZDIFF", "ZINTER", "ZINTERCARD",
            "ZUNION", "ZSCAN", "XLEN", "XRANGE", "XREVRANGE", "XREAD", "XPENDING",
            "XINFO CONSUMERS", "XINFO GROUPS", "XINFO STREAM", "XINFO HELP",
            "PFCOUNT", "GEOHASH", "GEOPOS", "GEODIST", "GEOSEARCH", "ROLE", "LASTSAVE",
            "PUBSUB CHANNELS", "PUBSUB NUMSUB", "PUBSUB NUMPAT",
            "PUBSUB SHARDCHANNELS", "PUBSUB SHARDNUMSUB", "PUBSUB HELP",
            "KEYS");

    private static final String BLOCKED_COMMAND_TEMPLATE =
            "Command %s is blocked for safety by RediBoard command policy.";
    private static final String BLOCKED_SUBCOMMAND_TEMPLATE =
            "Command %s %s is blocked for safety by RediBoard command policy.";
    private static final String BLOCKED_STREAM_BLOCK_TEMPLATE =
            "Command %s with BLOCK option is not permitted in the stateless CLI console.";
    private static final String ALLOWLIST_BLOCKED_TEMPLATE =
            "Command %s is not permitted while strict CLI allowlist mode is enabled.";
    private static final String KEYS_WARNING_MESSAGE =
            "Command KEYS blocks the single-threaded Redis event loop on large keyspaces. "
                    + "Use SCAN instead, or confirm execution with acknowledgeWarning=true.";
    private static final String FLUSHDB_WARNING_MESSAGE =
            "Command FLUSHDB permanently deletes all keys in the selected database. "
                    + "Confirm execution with acknowledgeWarning=true.";
    private static final String EXPENSIVE_ON_WARNING_TEMPLATE =
            "Command %s has O(N) complexity and can stall Redis on large collections. "
                    + "Confirm execution with acknowledgeWarning=true.";

    private final CliSafetyProperties safetyProperties;

    public void verifyCliEnabled() {
        if (!safetyProperties.enabled()) {
            throw new CliDisabledException();
        }
    }

    public void verifyStaticSafety(ParsedCliCommand command) {
        String commandName = command.commandName();
        String subCommand = command.subCommand();

        if (ALWAYS_BLOCKED_COMMANDS.contains(commandName)) {
            throw new DangerousCommandException(BLOCKED_COMMAND_TEMPLATE.formatted(commandName));
        }

        Set<String> deniedSubs = BLOCKED_SUBCOMMANDS.get(commandName);
        if (deniedSubs != null && subCommand != null && deniedSubs.contains(subCommand)) {
            throw new DangerousCommandException(
                    BLOCKED_SUBCOMMAND_TEMPLATE.formatted(commandName, subCommand));
        }

        if (BLOCKING_STREAM_COMMANDS.contains(commandName) && containsBlockOption(command)) {
            throw new DangerousCommandException(BLOCKED_STREAM_BLOCK_TEMPLATE.formatted(commandName));
        }

        if (safetyProperties.allowlistEnabled()
                && !safetyProperties.allowedCommands().contains(commandName)) {
            throw new DangerousCommandException(ALLOWLIST_BLOCKED_TEMPLATE.formatted(commandName));
        }
    }

    public void verifyWarningAcknowledged(ParsedCliCommand command) {
        if (command.acknowledgeWarning()) {
            return;
        }
        CliCommandRisk risk = classifyWarningRisk(command);
        if (risk != null) {
            throw new DangerousCommandException(
                    resolveWarningMessage(command.commandName(), risk),
                    risk);
        }
    }

    private static CliCommandRisk classifyWarningRisk(ParsedCliCommand command) {
        String commandName = command.commandName();
        if (CMD_KEYS.equals(commandName)) {
            return CliCommandRisk.KEYS;
        }
        if (CMD_FLUSHDB.equals(commandName)) {
            return CliCommandRisk.FLUSHDB;
        }
        if (EXPENSIVE_ON_COMMANDS.contains(commandName)
                || isUnboundedRangeCommand(command)
                || isUnboundedCountCommand(command)) {
            return CliCommandRisk.EXPENSIVE;
        }
        return null;
    }

    private static String resolveWarningMessage(String commandName, CliCommandRisk risk) {
        return switch (risk) {
            case KEYS -> KEYS_WARNING_MESSAGE;
            case FLUSHDB -> FLUSHDB_WARNING_MESSAGE;
            case EXPENSIVE -> EXPENSIVE_ON_WARNING_TEMPLATE.formatted(commandName);
        };
    }

    private static boolean isUnboundedRangeCommand(ParsedCliCommand command) {
        String commandName = command.commandName();
        List<String> args = command.arguments();
        if (args.size() < MIN_RANGE_ARGUMENT_COUNT) {
            return false;
        }
        if (STREAM_RANGE_COMMANDS.contains(commandName)) {
            return !hasBoundedKeywordCount(args, MIN_RANGE_ARGUMENT_COUNT, OPT_COUNT, OPTION_VALUE_OFFSET);
        }
        if (SCORE_OR_LEX_RANGE_COMMANDS.contains(commandName)
                || (CMD_ZRANGE.equals(commandName) && hasRangeFilterKeyword(args))) {
            return !hasBoundedKeywordCount(args, MIN_RANGE_ARGUMENT_COUNT, OPT_LIMIT, LIMIT_COUNT_OFFSET);
        }
        if (!INDEX_RANGE_COMMANDS.contains(commandName)) {
            return false;
        }
        Long start = parseSignedLong(args.get(RANGE_START_INDEX));
        Long stop = parseSignedLong(args.get(RANGE_STOP_INDEX));
        return start != null && stop != null && isUnboundedIndexPair(start, stop);
    }

    private static boolean isUnboundedCountCommand(ParsedCliCommand command) {
        String commandName = command.commandName();
        List<String> args = command.arguments();
        if (CURSOR_SCAN_COMMANDS.contains(commandName)) {
            int optionStartIndex = CMD_SCAN.equals(commandName)
                    ? SCAN_CURSOR_OPTION_START_INDEX
                    : COLLECTION_SCAN_OPTION_START_INDEX;
            return hasOptionOutsideSafeRange(args, optionStartIndex, OPT_COUNT, MIN_POSITIVE_COUNT);
        }
        if (RANDOM_SAMPLE_COMMANDS.contains(commandName)) {
            if (args.size() <= RANDOM_COUNT_INDEX) {
                return false;
            }
            Long count = parseSignedLong(args.get(RANDOM_COUNT_INDEX));
            return count != null && !isWithinSafeSpan(count, MIN_ZERO_COUNT);
        }
        if (CMD_MEMORY.equals(commandName) && SUBCMD_USAGE.equals(command.subCommand())) {
            return hasOptionOutsideSafeRange(args, MEMORY_SAMPLES_START_INDEX, OPT_SAMPLES, MIN_POSITIVE_COUNT);
        }
        return false;
    }

    private static boolean hasRangeFilterKeyword(List<String> args) {
        for (int index = MIN_RANGE_ARGUMENT_COUNT; index < args.size(); index++) {
            String token = args.get(index).toUpperCase(Locale.ROOT);
            if (OPT_BYSCORE.equals(token) || OPT_BYLEX.equals(token)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasBoundedKeywordCount(
            List<String> args, int startIndex, String keyword, int countOffset) {
        for (int index = startIndex; index + countOffset < args.size(); index++) {
            if (keyword.equals(args.get(index).toUpperCase(Locale.ROOT))) {
                Long count = parseSignedLong(args.get(index + countOffset));
                return count != null && isWithinSafeSpan(count, MIN_ZERO_COUNT);
            }
        }
        return false;
    }

    private static boolean hasOptionOutsideSafeRange(
            List<String> args, int startIndex, String optionKeyword, long minInclusive) {
        for (int index = startIndex; index + OPTION_VALUE_OFFSET < args.size(); index += OPTION_PAIR_STEP) {
            if (optionKeyword.equals(args.get(index).toUpperCase(Locale.ROOT))) {
                Long value = parseSignedLong(args.get(index + OPTION_VALUE_OFFSET));
                if (value != null && !isWithinSafeSpan(value, minInclusive)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isWithinSafeSpan(long value, long minInclusive) {
        return value >= minInclusive && value <= MAX_SAFE_RANGE_SPAN;
    }

    private static boolean isUnboundedIndexPair(long start, long stop) {
        if (start >= 0 && stop < 0) {
            return true;
        }
        return stop >= start && ((double) stop - (double) start) >= MAX_SAFE_RANGE_SPAN;
    }

    private static Long parseSignedLong(String token) {
        if (StringUtils.isBlank(token)) {
            return null;
        }
        try {
            return Long.valueOf(token);
        } catch (NumberFormatException ex) {
            log.debug("Ignoring non-numeric Redis range bound '{}': {}", token, ex.getMessage());
            return null;
        }
    }

    public boolean isReadOnlyCommand(ParsedCliCommand command, Set<String> dynamicReadOnlyCommands) {
        String commandName = command.commandName();
        if (CMD_FLUSHDB.equals(commandName)) {
            return false;
        }
        Set<String> allowedReadOnly =
                dynamicReadOnlyCommands != null && !dynamicReadOnlyCommands.isEmpty()
                        ? dynamicReadOnlyCommands
                        : BASELINE_READONLY_COMMANDS;
        String subCommand = command.subCommand();
        if (subCommand != null
                && allowedReadOnly.contains(qualifiedCommand(commandName, subCommand))) {
            return true;
        }
        return !CONTAINER_COMMANDS.contains(commandName) && allowedReadOnly.contains(commandName);
    }

    private static String qualifiedCommand(String commandName, String subCommand) {
        return commandName + SUBCOMMAND_DELIMITER + subCommand;
    }

    private static boolean containsBlockOption(ParsedCliCommand command) {
        List<String> args = command.arguments();
        int index = 0;
        while (index < args.size()) {
            String option = args.get(index).toUpperCase(Locale.ROOT);
            if (OPT_STREAMS.equals(option)) {
                return false;
            }
            if (BLOCK_ARGUMENT.equals(option)) {
                return true;
            }
            if (OPT_COUNT.equals(option)) {
                index += COUNT_OPTION_TOKENS;
                continue;
            }
            if (OPT_GROUP.equals(option)) {
                index += GROUP_OPTION_TOKENS;
                continue;
            }
            index++;
        }
        return false;
    }
}
