package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.lettuce.core.RedisException;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.output.IntegerOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.CommandType;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

@Slf4j
public final class RedisKeyMetadataHelper {

    public static final int MAX_SCAN_ITERATIONS = 20;
    public static final long DEFAULT_METRIC_ZERO = 0L;
    public static final long NO_TTL = -1L;
    public static final long MAX_COLLECTION_PAGE_BYTES = 4_194_304L;
    public static final long MAX_SINGLE_PAGE_HARD_BYTES = 10_485_760L;

    static final int MEMORY_USAGE_SAMPLES = 5;
    private static final String MEMORY_USAGE_SUBCOMMAND = "USAGE";
    private static final String MEMORY_SAMPLES_KEYWORD = "SAMPLES";
    private static final long MILLIS_PER_SECOND = 1_000L;
    private static final String UNSUPPORTED_KEY_TYPE_TEMPLATE =
            "Key '%s' is of type '%s'; only '%s' keys are supported in this endpoint";
    private static final String PAGE_TOO_LARGE_TEMPLATE =
            "Key '%s' page size (%d bytes) exceeds maximum loadable limit of %d bytes";

    private RedisKeyMetadataHelper() {
    }

    public static Mono<RedisDataType> resolveExistingKeyType(
            RedisReactiveCommands<String, String> commands, String key) {
        return commands.type(key)
                .defaultIfEmpty(RedisDataType.NONE.value())
                .flatMap(rawType -> {
                    RedisDataType resolvedType = RedisDataType.fromRedisType(rawType);
                    if (resolvedType == RedisDataType.NONE) {
                        return Mono.error(new KeyNotFoundException(key));
                    }
                    return Mono.just(resolvedType);
                });
    }

    public static Mono<Void> validateKeyType(
            RedisReactiveCommands<String, String> commands, String key, RedisDataType expectedType) {
        return resolveExistingKeyType(commands, key)
                .flatMap(resolvedType -> {
                    if (resolvedType != expectedType) {
                        return Mono.error(new IllegalArgumentException(UNSUPPORTED_KEY_TYPE_TEMPLATE.formatted(
                                key, resolvedType.value(), expectedType.value())));
                    }
                    return Mono.empty();
                });
    }

    public static Mono<Long> fetchPttlSeconds(RedisReactiveCommands<String, String> commands, String key) {
        return commands.pttl(key)
                .defaultIfEmpty(NO_TTL)
                .map(RedisKeyMetadataHelper::convertPttlToSeconds);
    }

    public static Mono<Long> fetchMemoryUsage(RedisReactiveCommands<String, String> commands, String key) {
        CommandArgs<String, String> args = new CommandArgs<>(StringCodec.UTF8)
                .add(MEMORY_USAGE_SUBCOMMAND)
                .addKey(key)
                .add(MEMORY_SAMPLES_KEYWORD)
                .add(MEMORY_USAGE_SAMPLES);
        return commands.<Long>dispatch(
                        CommandType.MEMORY, new IntegerOutput<>(StringCodec.UTF8), args)
                .next()
                .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                .onErrorResume(RedisException.class, ex -> {
                    log.debug("Falling back to 0 memory usage for key '{}': {}", key, ex.getMessage());
                    return Mono.just(DEFAULT_METRIC_ZERO);
                });
    }

    public static long convertPttlToSeconds(long pttlMs) {
        if (pttlMs <= 0L) {
            return pttlMs;
        }
        return ((pttlMs - 1L) / MILLIS_PER_SECOND) + 1L;
    }

    public static String resolveNextCursor(ScanCursor cursorResult) {
        String rawCursor = cursorResult.getCursor();
        return cursorResult.isFinished() || KeyScanQuery.INITIAL_CURSOR.equals(rawCursor)
                ? KeyScanQuery.INITIAL_CURSOR
                : rawCursor;
    }

    public static ScanArgs buildPatternScanArgs(String pattern, int count) {
        return ScanArgs.Builder.matches(pattern).limit(count);
    }

    public static long utf8ByteLength(String value) {
        return value == null ? DEFAULT_METRIC_ZERO : value.getBytes(StandardCharsets.UTF_8).length;
    }

    public static void verifyHardPageByteLimit(String key, long totalBytes) {
        if (totalBytes > MAX_SINGLE_PAGE_HARD_BYTES) {
            throw new IllegalArgumentException(
                    PAGE_TOO_LARGE_TEMPLATE.formatted(key, totalBytes, MAX_SINGLE_PAGE_HARD_BYTES));
        }
    }
}
