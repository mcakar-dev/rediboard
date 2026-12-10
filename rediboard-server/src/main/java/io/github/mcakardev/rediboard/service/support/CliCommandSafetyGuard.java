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
            "BGSAVE", "BGREWRITEAOF", "SAVE", "MIGRATE", "RESTORE", "RESTORE-ASKING",
            "FAILOVER", "LATENCY", "MOVE", "DUMP", "PUBLISH", "SPUBLISH",
            "SELECT", "AUTH", "HELLO", "QUIT", "RESET", "READONLY", "READWRITE", "ASKING",
            "SUBSCRIBE", "PSUBSCRIBE", "SSUBSCRIBE", "UNSUBSCRIBE", "PUNSUBSCRIBE", "SUNSUBSCRIBE",
            "MULTI", "EXEC", "DISCARD", "WATCH", "UNWATCH",
            "BLPOP", "BRPOP", "BRPOPLPUSH", "BLMOVE", "BLMPOP", "BZPOPMIN", "BZPOPMAX", "BZMPOP",
            "WAIT", "WAITAOF", "EVAL", "EVALSHA", "EVAL_RO", "EVALSHA_RO", "FCALL", "FCALL_RO",
            "SYNC", "PSYNC", "REPLCONF", "PFDEBUG", "PFSELFTEST");

    private static final Map<String, Set<String>> ALLOWED_CONTAINER_SUBCOMMANDS = Map.of(
            "MEMORY", Set.of("USAGE", "HELP"),
            "OBJECT", Set.of("ENCODING", "FREQ", "IDLETIME", "REFCOUNT", "HELP"),
            "XINFO", Set.of("CONSUMERS", "GROUPS", "STREAM", "HELP"),
            "PUBSUB", Set.of("CHANNELS", "NUMSUB", "NUMPAT", "SHARDCHANNELS", "SHARDNUMSUB", "HELP"),
            "COMMAND", Set.of("COUNT", "DOCS", "GETKEYS", "GETKEYSANDFLAGS", "INFO", "LIST", "HELP"));

    public static final Set<String> CONTAINER_COMMANDS = Set.of(
            "MEMORY", "OBJECT", "XINFO", "PUBSUB", "COMMAND", "CONFIG", "CLIENT",
            "CLUSTER", "SCRIPT", "FUNCTION", "MODULE", "ACL", "SLOWLOG");

    private static final Set<String> BLOCKING_STREAM_COMMANDS = Set.of("XREAD", "XREADGROUP");
    private static final String BLOCK_ARGUMENT = "BLOCK";
    private static final String OPT_STREAMS = "STREAMS";
    private static final String OPT_COUNT = "COUNT";
    private static final String OPT_GROUP = "GROUP";
    private static final String OPT_MATCH = "MATCH";
    private static final String OPT_TYPE = "TYPE";
    private static final String OPT_DB = "DB";
    private static final Set<String> VALUE_BEARING_SCAN_OPTIONS = Set.of(OPT_MATCH, OPT_TYPE);
    private static final int COUNT_OPTION_TOKENS = 2;
    private static final int GROUP_OPTION_TOKENS = 3;
    private static final int COPY_OPTION_START_INDEX = 2;
    private static final String SUBCOMMAND_DELIMITER = " ";

    private static final String CMD_KEYS = "KEYS";
    private static final String CMD_FLUSHDB = "FLUSHDB";
    private static final String CMD_ZRANGE = "ZRANGE";
    private static final String CMD_SCAN = "SCAN";
    private static final String CMD_MEMORY = "MEMORY";
    private static final String CMD_COPY = "COPY";
    private static final String CMD_SETRANGE = "SETRANGE";
    private static final String CMD_SETBIT = "SETBIT";
    private static final String SUBCMD_USAGE = "USAGE";
    private static final String OPT_BYSCORE = "BYSCORE";
    private static final String OPT_BYLEX = "BYLEX";
    private static final String OPT_LIMIT = "LIMIT";
    private static final String OPT_SAMPLES = "SAMPLES";
    private static final Set<String> EXPENSIVE_ON_COMMANDS = Set.of(
            "SMEMBERS", "SINTER", "SUNION", "SDIFF", "SINTERSTORE", "SUNIONSTORE", "SDIFFSTORE",
            "ZUNION", "ZINTER", "ZDIFF", "ZUNIONSTORE", "ZINTERSTORE", "ZDIFFSTORE",
            "HGETALL", "HKEYS", "HVALS", "LCS", "SORT", "SORT_RO", "BITFIELD");
    private static final Set<String> INDEX_RANGE_COMMANDS =
            Set.of("LRANGE", "ZRANGE", "ZREVRANGE", "GETRANGE", "SUBSTR");
    private static final Set<String> SCORE_OR_LEX_RANGE_COMMANDS = Set.of(
            "ZRANGEBYSCORE", "ZREVRANGEBYSCORE", "ZRANGEBYLEX", "ZREVRANGEBYLEX");
    private static final Set<String> STREAM_RANGE_COMMANDS = Set.of("XRANGE", "XREVRANGE");
    private static final Set<String> CURSOR_SCAN_COMMANDS = Set.of("SCAN", "HSCAN", "SSCAN", "ZSCAN");
    private static final Set<String> RANDOM_SAMPLE_COMMANDS = Set.of("SRANDMEMBER", "HRANDFIELD", "ZRANDMEMBER");
    private static final long MAX_SAFE_RANGE_SPAN = 1_000L;
    private static final long MAX_SAFE_SETRANGE_OFFSET = 1_048_576L;
    private static final long MAX_SAFE_SETBIT_OFFSET = 8_388_608L;
    private static final long MIN_ZERO_COUNT = 0L;
    private static final long MIN_POSITIVE_COUNT = 1L;
    private static final int MIN_RANGE_ARGUMENT_COUNT = 3;
    private static final int SPARSE_OFFSET_INDEX = 1;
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
            "EXPIRETIME", "PEXPIRETIME", "EXISTS",
            "OBJECT ENCODING", "OBJECT FREQ", "OBJECT IDLETIME", "OBJECT REFCOUNT", "OBJECT HELP",
            "MEMORY USAGE", "MEMORY HELP",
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
    private static final String BLOCKED_STREAM_BLOCK_TEMPLATE =
            "Command %s with BLOCK option is not permitted in the stateless CLI console.";
    private static final String BLOCKED_CROSS_DB_COPY_MESSAGE =
            "Command COPY with DB option is blocked to preserve database isolation.";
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

        if (CONTAINER_COMMANDS.contains(commandName)) {
            Set<String> allowedSubs = ALLOWED_CONTAINER_SUBCOMMANDS.get(commandName);
            if (allowedSubs == null || subCommand == null || !allowedSubs.contains(subCommand)) {
                String blockedTarget = subCommand != null
                        ? qualifiedCommand(commandName, subCommand)
                        : commandName;
                throw new DangerousCommandException(BLOCKED_COMMAND_TEMPLATE.formatted(blockedTarget));
            }
        }

        if (CMD_COPY.equals(commandName)
                && hasTokenFromIndex(command.arguments(), COPY_OPTION_START_INDEX, OPT_DB)) {
            throw new DangerousCommandException(BLOCKED_CROSS_DB_COPY_MESSAGE);
        }

        if (BLOCKING_STREAM_COMMANDS.contains(commandName) && containsBlockOption(command)) {
            throw new DangerousCommandException(BLOCKED_STREAM_BLOCK_TEMPLATE.formatted(commandName));
        }

        if (safetyProperties.allowlistEnabled()) {
            String allowlistKey = CONTAINER_COMMANDS.contains(commandName)
                    ? qualifiedCommand(commandName, subCommand)
                    : commandName;
            if (!safetyProperties.allowedCommands().contains(allowlistKey)) {
                throw new DangerousCommandException(ALLOWLIST_BLOCKED_TEMPLATE.formatted(allowlistKey));
            }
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
                || isUnboundedCountCommand(command)
                || isUnboundedStreamReadCommand(command)
                || isLargeOffsetSparseWriteCommand(command)) {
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

    private static boolean isUnboundedStreamReadCommand(ParsedCliCommand command) {
        if (!BLOCKING_STREAM_COMMANDS.contains(command.commandName())) {
            return false;
        }
        List<String> args = command.arguments();
        boolean hasBoundedCount = false;
        int index = 0;
        while (index < args.size()) {
            String option = args.get(index).toUpperCase(Locale.ROOT);
            if (OPT_STREAMS.equals(option)) {
                return !hasBoundedCount;
            }
            if (OPT_COUNT.equals(option)) {
                if (index + OPTION_VALUE_OFFSET >= args.size()) {
                    return true;
                }
                Long count = parseSignedLong(args.get(index + OPTION_VALUE_OFFSET));
                if (count == null || !isWithinSafeSpan(count, MIN_POSITIVE_COUNT)) {
                    return true;
                }
                hasBoundedCount = true;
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

    private static boolean isLargeOffsetSparseWriteCommand(ParsedCliCommand command) {
        String commandName = command.commandName();
        if (!CMD_SETRANGE.equals(commandName) && !CMD_SETBIT.equals(commandName)) {
            return false;
        }
        List<String> args = command.arguments();
        if (args.size() <= SPARSE_OFFSET_INDEX) {
            return false;
        }
        Long offset = parseSignedLong(args.get(SPARSE_OFFSET_INDEX));
        if (offset == null) {
            return false;
        }
        long maxSafeOffset = CMD_SETRANGE.equals(commandName)
                ? MAX_SAFE_SETRANGE_OFFSET
                : MAX_SAFE_SETBIT_OFFSET;
        return offset > maxSafeOffset;
    }

    private static boolean hasTokenFromIndex(List<String> args, int startIndex, String targetToken) {
        for (int index = startIndex; index < args.size(); index++) {
            if (targetToken.equals(args.get(index).toUpperCase(Locale.ROOT))) {
                return true;
            }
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
        int index = startIndex;
        while (index < args.size()) {
            String token = args.get(index).toUpperCase(Locale.ROOT);
            if (optionKeyword.equals(token)) {
                if (index + OPTION_VALUE_OFFSET >= args.size()) {
                    return false;
                }
                Long value = parseSignedLong(args.get(index + OPTION_VALUE_OFFSET));
                if (value != null && !isWithinSafeSpan(value, minInclusive)) {
                    return true;
                }
                index += OPTION_PAIR_STEP;
                continue;
            }
            if (VALUE_BEARING_SCAN_OPTIONS.contains(token)) {
                index += OPTION_PAIR_STEP;
                continue;
            }
            index++;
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
