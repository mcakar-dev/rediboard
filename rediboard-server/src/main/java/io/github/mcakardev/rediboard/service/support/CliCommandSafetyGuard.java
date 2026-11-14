package io.github.mcakardev.rediboard.service.support;

import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.exception.DangerousCommandException;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CliCommandSafetyGuard {

    private static final Set<String> ALWAYS_BLOCKED_COMMANDS = Set.of(
            "FLUSHALL", "SHUTDOWN", "DEBUG", "MONITOR", "REPLICAOF", "SLAVEOF", "SWAPDB",
            "BGSAVE", "BGREWRITEAOF", "SAVE", "MIGRATE", "RESTORE", "FAILOVER", "LATENCY",
            "SELECT", "AUTH", "HELLO", "QUIT", "RESET", "SUBSCRIBE", "PSUBSCRIBE", "SSUBSCRIBE",
            "UNSUBSCRIBE", "PUNSUBSCRIBE", "SUNSUBSCRIBE", "MULTI", "EXEC", "DISCARD", "WATCH",
            "UNWATCH", "BLPOP", "BRPOP", "BRPOPLPUSH", "BLMOVE", "BLMPOP", "BZPOPMIN",
            "BZPOPMAX", "BZMPOP", "WAIT", "WAITAOF", "EVAL", "EVALSHA", "EVAL_RO",
            "EVALSHA_RO", "FCALL", "FCALL_RO");

    private static final Map<String, Set<String>> BLOCKED_SUBCOMMANDS = Map.of(
            "CONFIG", Set.of("SET", "REWRITE", "RESETSTAT"),
            "CLIENT", Set.of("KILL", "PAUSE", "UNPAUSE", "REPLY", "TRACKING", "SETNAME", "SETINFO", "NO-EVICT", "NO-TOUCH", "CACHING"),
            "CLUSTER", Set.of("FAILOVER", "RESET", "ADDSLOTS", "DELSLOTS", "FLUSHSLOTS", "FORGET", "MEET", "REPLICATE", "SETSLOT", "SAVECONFIG", "BUMPCONFIGEPOCH"),
            "SCRIPT", Set.of("FLUSH", "KILL", "LOAD", "DEBUG"),
            "FUNCTION", Set.of("FLUSH", "KILL", "DELETE", "LOAD", "RESTORE"),
            "MODULE", Set.of("LOAD", "UNLOAD", "LOADEX"),
            "ACL", Set.of("SETUSER", "DELUSER", "LOAD", "SAVE"),
            "SLOWLOG", Set.of("RESET"));

    private static final Set<String> BLOCKING_STREAM_COMMANDS = Set.of("XREAD", "XREADGROUP");
    private static final String BLOCK_ARGUMENT = "BLOCK";
    private static final String CMD_KEYS = "KEYS";
    private static final String CMD_FLUSHDB = "FLUSHDB";

    public static final Set<String> BASELINE_READONLY_COMMANDS = Set.of(
            "PING", "ECHO", "DBSIZE", "TIME", "INFO", "SCAN", "TYPE", "TTL", "PTTL",
            "EXPIRETIME", "PEXPIRETIME", "EXISTS", "DUMP", "OBJECT", "MEMORY", "COMMAND",
            "GET", "MGET", "STRLEN", "GETRANGE", "SUBSTR", "GETBIT", "BITCOUNT", "BITPOS",
            "LCS", "HGET", "HMGET", "HGETALL", "HKEYS", "HVALS", "HLEN", "HEXISTS",
            "HRANDFIELD", "HSCAN", "HSTRLEN", "LLEN", "LRANGE", "LINDEX", "LPOS", "SCARD",
            "SMEMBERS", "SISMEMBER", "SMISMEMBER", "SRANDMEMBER", "SDIFF", "SINTER",
            "SINTERCARD", "SUNION", "SSCAN", "ZCARD", "ZRANGE", "ZREVRANGE", "ZRANGEBYSCORE",
            "ZREVRANGEBYSCORE", "ZRANGEBYLEX", "ZREVRANGEBYLEX", "ZSCORE", "ZMSCORE", "ZRANK",
            "ZREVRANK", "ZCOUNT", "ZLEXCOUNT", "ZRANDMEMBER", "ZDIFF", "ZINTER", "ZINTERCARD",
            "ZUNION", "ZSCAN", "XLEN", "XRANGE", "XREVRANGE", "XREAD", "XINFO", "XPENDING",
            "PFCOUNT", "GEOHASH", "GEOPOS", "GEODIST", "GEOSEARCH", "ROLE", "LASTSAVE",
            "PUBSUB", "KEYS");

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

    private final CliSafetyProperties safetyProperties;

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
        String commandName = command.commandName();
        if (CMD_KEYS.equals(commandName) && !command.acknowledgeWarning()) {
            throw new DangerousCommandException(KEYS_WARNING_MESSAGE);
        }

        if (CMD_FLUSHDB.equals(commandName) && !command.acknowledgeWarning()) {
            throw new DangerousCommandException(FLUSHDB_WARNING_MESSAGE);
        }
    }

    public boolean isReadOnlyCommand(ParsedCliCommand command, Set<String> dynamicReadOnlyCommands) {
        String commandName = command.commandName();
        if (CMD_FLUSHDB.equals(commandName)) {
            return false;
        }
        if (dynamicReadOnlyCommands != null && !dynamicReadOnlyCommands.isEmpty()) {
            return dynamicReadOnlyCommands.contains(commandName);
        }
        return BASELINE_READONLY_COMMANDS.contains(commandName);
    }

    private static boolean containsBlockOption(ParsedCliCommand command) {
        return command.arguments().stream()
                .anyMatch(arg -> BLOCK_ARGUMENT.equals(arg.toUpperCase(Locale.ROOT)));
    }
}
