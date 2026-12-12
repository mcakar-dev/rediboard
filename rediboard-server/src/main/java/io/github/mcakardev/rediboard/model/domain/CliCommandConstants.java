package io.github.mcakardev.rediboard.model.domain;

import java.util.Set;

public final class CliCommandConstants {

    public static final Set<String> CONTAINER_COMMANDS = Set.of(
            "MEMORY", "OBJECT", "XINFO", "PUBSUB", "COMMAND", "CONFIG", "CLIENT",
            "CLUSTER", "SCRIPT", "FUNCTION", "MODULE", "ACL", "SLOWLOG");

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

    private CliCommandConstants() {}
}
