package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationCommand;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.domain.StringKeyWriteCommand;
import io.github.mcakardev.rediboard.model.enums.BulkOperationType;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.lettuce.core.KeyScanArgs;
import io.lettuce.core.KeyScanCursor;
import io.lettuce.core.RedisException;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.output.IntegerOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.CommandType;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisKeyClient implements ReactiveRedisKeyClient {

    static final int MAX_SCAN_ITERATIONS = 20;
    public static final long MAX_INLINE_STRING_BYTES = 1_048_576L;
    static final int MEMORY_USAGE_SAMPLES = 5;
    private static final String MEMORY_USAGE_SUBCOMMAND = "USAGE";
    private static final String MEMORY_SAMPLES_KEYWORD = "SAMPLES";
    private static final long DEFAULT_DB_SIZE = 0L;
    private static final long DEFAULT_METRIC_ZERO = 0L;
    private static final long NO_TTL = -1L;
    private static final long MILLIS_PER_SECOND = 1_000L;
    private static final String UNSUPPORTED_KEY_TYPE_TEMPLATE =
            "Key '%s' is of type '%s'; only 'string' keys are supported in this endpoint";

    private final RedisConnectionManager connectionManager;

    @Override
    public Mono<KeyScanPage> scanKeys(ConnectionTarget target, KeyScanQuery query) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> executeAdaptiveScan(commands, query));
    }

    @Override
    public Mono<RedisStringKeyDetail> getStringKey(ConnectionTarget target, String key, boolean force) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> fetchStringKeyDetail(commands, key, force));
    }

    @Override
    public Mono<RedisStringKeyDetail> setStringKey(ConnectionTarget target, StringKeyWriteCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> writeStringKey(commands, command)
                        .then(fetchStringKeyDetail(commands, command.key(), true)));
    }

    @Override
    public Mono<RedisStringKeyDetail> updateStringKey(ConnectionTarget target, StringKeyWriteCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> validateExistingStringAndWrite(commands, command));
    }

    @Override
    public Mono<Boolean> deleteKey(ConnectionTarget target, String key) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> commands.unlink(key)
                        .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                        .map(removedCount -> removedCount > DEFAULT_METRIC_ZERO));
    }

    @Override
    public Mono<BulkKeyOperationResult> executeBulkOperation(
            ConnectionTarget target, BulkKeyOperationCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> runBulkOperation(commands, command));
    }

    private static Mono<RedisStringKeyDetail> validateExistingStringAndWrite(
            RedisReactiveCommands<String, String> commands, StringKeyWriteCommand command) {
        String key = command.key();
        return commands.type(key)
                .defaultIfEmpty(RedisDataType.NONE.value())
                .flatMap(rawType -> {
                    RedisDataType resolvedType = RedisDataType.fromRedisType(rawType);
                    if (resolvedType == RedisDataType.NONE) {
                        return Mono.error(new KeyNotFoundException(key));
                    }
                    if (resolvedType != RedisDataType.STRING) {
                        return Mono.error(new IllegalArgumentException(
                                UNSUPPORTED_KEY_TYPE_TEMPLATE.formatted(key, resolvedType.value())));
                    }
                    return writeStringKey(commands, command)
                            .then(fetchStringKeyDetail(commands, key, true));
                });
    }

    private static Mono<Void> writeStringKey(
            RedisReactiveCommands<String, String> commands, StringKeyWriteCommand command) {
        Long ttl = command.ttl();
        if (ttl != null && ttl > DEFAULT_METRIC_ZERO) {
            return commands.set(command.key(), command.value(), SetArgs.Builder.ex(ttl)).then();
        }
        return commands.set(command.key(), command.value()).then();
    }

    private static Mono<RedisStringKeyDetail> fetchStringKeyDetail(
            RedisReactiveCommands<String, String> commands, String key, boolean force) {
        return commands.type(key)
                .defaultIfEmpty(RedisDataType.NONE.value())
                .flatMap(rawType -> validateAndFetchStringKey(commands, key, rawType, force));
    }

    private static Mono<RedisStringKeyDetail> validateAndFetchStringKey(
            RedisReactiveCommands<String, String> commands, String key, String rawType, boolean force) {
        RedisDataType resolvedType = RedisDataType.fromRedisType(rawType);
        if (resolvedType == RedisDataType.NONE) {
            return Mono.error(new KeyNotFoundException(key));
        }
        if (resolvedType != RedisDataType.STRING) {
            return Mono.error(new IllegalArgumentException(
                    UNSUPPORTED_KEY_TYPE_TEMPLATE.formatted(key, resolvedType.value())));
        }
        Mono<Long> pttlMono = commands.pttl(key).defaultIfEmpty(NO_TTL);
        Mono<Long> strlenMono = commands.strlen(key).defaultIfEmpty(DEFAULT_METRIC_ZERO);
        Mono<Long> memoryUsageMono = fetchMemoryUsage(commands, key);

        return Mono.zip(pttlMono, strlenMono, memoryUsageMono)
                .flatMap(tuple -> resolveStringValueAndBuildDetail(
                        commands,
                        key,
                        convertPttlToSeconds(tuple.getT1()),
                        tuple.getT2(),
                        tuple.getT3(),
                        force));
    }

    private static Mono<Long> fetchMemoryUsage(RedisReactiveCommands<String, String> commands, String key) {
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

    private static Mono<RedisStringKeyDetail> resolveStringValueAndBuildDetail(
            RedisReactiveCommands<String, String> commands,
            String key,
            long ttlSeconds,
            long sizeBytes,
            long memoryUsageBytes,
            boolean force) {
        if (!force && sizeBytes > MAX_INLINE_STRING_BYTES) {
            return Mono.just(new RedisStringKeyDetail(
                    key,
                    RedisDataType.STRING.value(),
                    ttlSeconds,
                    sizeBytes,
                    memoryUsageBytes,
                    RedisStringKeyDetail.UTF8_ENCODING,
                    true,
                    null));
        }
        return commands.get(key)
                .defaultIfEmpty(StringUtils.EMPTY)
                .map(value -> new RedisStringKeyDetail(
                        key,
                        RedisDataType.STRING.value(),
                        ttlSeconds,
                        sizeBytes,
                        memoryUsageBytes,
                        RedisStringKeyDetail.UTF8_ENCODING,
                        false,
                        value));
    }

    private static Mono<BulkKeyOperationResult> runBulkOperation(
            RedisReactiveCommands<String, String> commands, BulkKeyOperationCommand command) {
        List<String> keys = command.keys();
        BulkOperationType operation = command.operation();
        if (operation == BulkOperationType.DELETE) {
            String[] keyArray = keys.toArray(String[]::new);
            return commands.unlink(keyArray)
                    .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                    .map(removed -> new BulkKeyOperationResult(operation, keys.size(), removed));
        }
        if (operation == BulkOperationType.SET_TTL) {
            long ttlSeconds = command.ttl();
            return Flux.fromIterable(keys)
                    .flatMapSequential(key -> commands.expire(key, ttlSeconds).defaultIfEmpty(false))
                    .filter(Boolean.TRUE::equals)
                    .count()
                    .map(affected -> new BulkKeyOperationResult(operation, keys.size(), affected));
        }
        return Flux.fromIterable(keys)
                .flatMapSequential(key -> commands.persist(key).defaultIfEmpty(false))
                .filter(Boolean.TRUE::equals)
                .count()
                .map(affected -> new BulkKeyOperationResult(operation, keys.size(), affected));
    }

    private static Mono<KeyScanPage> executeAdaptiveScan(
            RedisReactiveCommands<String, String> commands, KeyScanQuery query) {
        KeyScanArgs scanArgs = buildScanArgs(query);
        Mono<Long> totalEstimateMono = commands.dbsize().defaultIfEmpty(DEFAULT_DB_SIZE);
        ScanAccumulator initialState = new ScanAccumulator(query.cursor(), Set.of(), List.of(), 0);
        Mono<ScanAccumulator> scanMono = iterateScan(commands, scanArgs, query, initialState);

        return Mono.zip(totalEstimateMono, scanMono)
                .map(tuple -> new KeyScanPage(
                        tuple.getT2().cursor(),
                        tuple.getT2().hasMore(),
                        tuple.getT1(),
                        tuple.getT2().summaries()));
    }

    private static KeyScanArgs buildScanArgs(KeyScanQuery query) {
        KeyScanArgs scanArgs = KeyScanArgs.Builder.matches(query.pattern()).limit(query.count());
        if (query.type() != null) {
            scanArgs.type(query.type().value());
        }
        return scanArgs;
    }

    private static Mono<ScanAccumulator> iterateScan(
            RedisReactiveCommands<String, String> commands,
            KeyScanArgs scanArgs,
            KeyScanQuery query,
            ScanAccumulator state) {
        return commands.scan(ScanCursor.of(state.cursor()), scanArgs)
                .flatMap(cursorResult -> advanceState(commands, query.type(), state, cursorResult))
                .flatMap(nextState -> shouldStopScan(nextState, query.count())
                        ? Mono.just(nextState)
                        : iterateScan(commands, scanArgs, query, nextState));
    }

    private static Mono<ScanAccumulator> advanceState(
            RedisReactiveCommands<String, String> commands,
            RedisDataType expectedType,
            ScanAccumulator state,
            KeyScanCursor<String> cursorResult) {
        Set<String> updatedSeenKeys = new LinkedHashSet<>(state.seenKeys());
        List<String> newKeys = new ArrayList<>();
        for (String key : cursorResult.getKeys()) {
            if (updatedSeenKeys.add(key)) {
                newKeys.add(key);
            }
        }
        String rawCursor = cursorResult.getCursor();
        String nextCursor = cursorResult.isFinished() || KeyScanQuery.INITIAL_CURSOR.equals(rawCursor)
                ? KeyScanQuery.INITIAL_CURSOR
                : rawCursor;

        return Flux.fromIterable(newKeys)
                .flatMapSequential(key -> fetchKeyMetadata(commands, key, expectedType))
                .collectList()
                .map(batchSummaries -> {
                    List<RedisKeySummary> combined = new ArrayList<>(state.summaries());
                    combined.addAll(batchSummaries);
                    return new ScanAccumulator(
                            nextCursor,
                            updatedSeenKeys,
                            combined,
                            state.iterations() + 1);
                });
    }

    private static boolean shouldStopScan(ScanAccumulator state, int targetCount) {
        return !state.hasMore()
                || state.summaries().size() >= targetCount
                || state.iterations() >= MAX_SCAN_ITERATIONS;
    }

    private static Mono<RedisKeySummary> fetchKeyMetadata(
            RedisReactiveCommands<String, String> commands, String key, RedisDataType expectedType) {
        Mono<String> typeMono = commands.type(key).defaultIfEmpty(RedisDataType.NONE.value());
        Mono<Long> pttlMono = commands.pttl(key).defaultIfEmpty(NO_TTL);
        return Mono.zip(typeMono, pttlMono)
                .flatMap(tuple -> toKeySummaryIfPresent(key, tuple.getT1(), tuple.getT2(), expectedType));
    }

    private static Mono<RedisKeySummary> toKeySummaryIfPresent(
            String key, String rawType, long pttlMs, RedisDataType expectedType) {
        RedisDataType resolvedType = RedisDataType.fromRedisType(rawType);
        if (resolvedType == RedisDataType.NONE) {
            return Mono.empty();
        }
        if (expectedType != null && resolvedType != expectedType) {
            return Mono.empty();
        }
        return Mono.just(new RedisKeySummary(key, resolvedType.value(), convertPttlToSeconds(pttlMs)));
    }

    static long convertPttlToSeconds(long pttlMs) {
        if (pttlMs <= 0L) {
            return pttlMs;
        }
        return ((pttlMs - 1L) / MILLIS_PER_SECOND) + 1L;
    }

    private record ScanAccumulator(
            String cursor,
            Set<String> seenKeys,
            List<RedisKeySummary> summaries,
            int iterations) {

        boolean hasMore() {
            return !KeyScanQuery.INITIAL_CURSOR.equals(cursor);
        }
    }
}
