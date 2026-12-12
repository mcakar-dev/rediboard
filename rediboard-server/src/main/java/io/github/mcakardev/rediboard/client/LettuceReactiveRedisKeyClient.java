package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.exception.KeyAlreadyExistsException;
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
import io.github.mcakardev.rediboard.util.GlobPatternMatcher;
import io.lettuce.core.KeyScanArgs;
import io.lettuce.core.KeyScanCursor;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisKeyClient implements ReactiveRedisKeyClient {

    static final int MAX_SCAN_ITERATIONS = RedisKeyMetadataHelper.MAX_SCAN_ITERATIONS;
    static final int FILTERED_SCAN_BATCH_SIZE = 500;
    static final int MAX_METADATA_FETCHES_PER_SCAN = 1_000;
    static final int METADATA_CONCURRENCY = 32;
    public static final long MAX_INLINE_STRING_BYTES = 1_048_576L;
    public static final long MAX_FORCED_STRING_BYTES = 10_485_760L;
    private static final int EXACT_LOOKUP_ITERATIONS = 1;
    private static final long DEFAULT_DB_SIZE = 0L;
    private static final long DEFAULT_METRIC_ZERO = RedisKeyMetadataHelper.DEFAULT_METRIC_ZERO;
    private static final long NO_TTL = RedisKeyMetadataHelper.NO_TTL;
    private static final String STRING_TOO_LARGE_TEMPLATE =
            "String key '%s' size (%d bytes) exceeds maximum loadable limit of %d bytes";

    private final RedisConnectionManager connectionManager;

    @Override
    public Mono<KeyScanPage> scanKeys(ConnectionTarget target, KeyScanQuery query) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> executeAdaptiveScan(commands, query));
    }

    @Override
    public Mono<RedisDataType> resolveKeyType(ConnectionTarget target, String key) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.resolveExistingKeyType(commands, key));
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
                .flatMap(commands -> createStringKey(commands, command)
                        .then(Mono.defer(() -> fetchStringKeyDetail(commands, command.key(), true))));
    }

    @Override
    public Mono<RedisStringKeyDetail> updateStringKey(ConnectionTarget target, StringKeyWriteCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.STRING)
                        .then(Mono.defer(() -> updateStringKeyValue(commands, command)
                                .then(Mono.defer(() -> fetchStringKeyDetail(commands, command.key(), true))))));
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

    private static Mono<Void> createStringKey(
            RedisReactiveCommands<String, String> commands, StringKeyWriteCommand command) {
        SetArgs args = SetArgs.Builder.nx();
        Long ttl = command.ttl();
        if (ttl != null && ttl > DEFAULT_METRIC_ZERO) {
            args.ex(ttl);
        }
        return commands.set(command.key(), command.value(), args)
                .switchIfEmpty(Mono.error(new KeyAlreadyExistsException(command.key())))
                .then();
    }

    private static Mono<Void> updateStringKeyValue(
            RedisReactiveCommands<String, String> commands, StringKeyWriteCommand command) {
        Long ttl = command.ttl();
        if (ttl == null) {
            return commands.set(command.key(), command.value(), SetArgs.Builder.keepttl()).then();
        }
        if (ttl > DEFAULT_METRIC_ZERO) {
            return commands.set(command.key(), command.value(), SetArgs.Builder.ex(ttl)).then();
        }
        return commands.set(command.key(), command.value()).then();
    }

    private static Mono<RedisStringKeyDetail> fetchStringKeyDetail(
            RedisReactiveCommands<String, String> commands, String key, boolean force) {
        Mono<Long> ttlSecondsMono = RedisKeyMetadataHelper.fetchPttlSeconds(commands, key);
        Mono<Long> strlenMono = commands.strlen(key).defaultIfEmpty(DEFAULT_METRIC_ZERO);
        Mono<Long> memoryUsageMono = RedisKeyMetadataHelper.fetchMemoryUsage(commands, key);

        return Mono.zip(ttlSecondsMono, strlenMono, memoryUsageMono)
                .flatMap(tuple -> resolveStringValueAndBuildDetail(
                        commands,
                        key,
                        tuple.getT1(),
                        tuple.getT2(),
                        tuple.getT3(),
                        force));
    }

    private static Mono<RedisStringKeyDetail> resolveStringValueAndBuildDetail(
            RedisReactiveCommands<String, String> commands,
            String key,
            long ttlSeconds,
            long sizeBytes,
            long memoryUsageBytes,
            boolean force) {
        if (sizeBytes > MAX_FORCED_STRING_BYTES && force) {
            return Mono.error(new IllegalArgumentException(
                    STRING_TOO_LARGE_TEMPLATE.formatted(key, sizeBytes, MAX_FORCED_STRING_BYTES)));
        }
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
                    .flatMapSequential(
                            key -> commands.expire(key, ttlSeconds).defaultIfEmpty(false),
                            METADATA_CONCURRENCY)
                    .filter(Boolean.TRUE::equals)
                    .count()
                    .map(affected -> new BulkKeyOperationResult(operation, keys.size(), affected));
        }
        return Flux.fromIterable(keys)
                .flatMapSequential(
                        key -> commands.persist(key).defaultIfEmpty(false),
                        METADATA_CONCURRENCY)
                .filter(Boolean.TRUE::equals)
                .count()
                .map(affected -> new BulkKeyOperationResult(operation, keys.size(), affected));
    }

    private static Mono<KeyScanPage> executeAdaptiveScan(
            RedisReactiveCommands<String, String> commands, KeyScanQuery query) {
        return Mono.defer(() -> {
            Predicate<String> excludePredicate = GlobPatternMatcher.createExcludePredicate(query.excludePattern());
            Mono<Long> totalEstimateMono = commands.dbsize().defaultIfEmpty(DEFAULT_DB_SIZE);
            Mono<ScanState> scanMono = isExactKeyLookup(query)
                    ? executeExactKeyLookup(commands, query, excludePredicate)
                    : iterateScan(commands, query, excludePredicate, new ScanState(query.cursor()));

            return Mono.zip(totalEstimateMono, scanMono)
                    .map(tuple -> new KeyScanPage(
                            tuple.getT2().cursor,
                            tuple.getT2().hasMore(),
                            tuple.getT1(),
                            List.copyOf(tuple.getT2().summaries)));
        });
    }

    private static boolean isExactKeyLookup(KeyScanQuery query) {
        return KeyScanQuery.INITIAL_CURSOR.equals(query.cursor())
                && !GlobPatternMatcher.containsGlobWildcards(query.pattern());
    }

    private static Mono<ScanState> executeExactKeyLookup(
            RedisReactiveCommands<String, String> commands,
            KeyScanQuery query,
            Predicate<String> excludePredicate) {
        Mono<List<RedisKeySummary>> summariesMono = excludePredicate.test(query.pattern())
                ? Mono.just(List.of())
                : fetchKeyMetadata(commands, query.pattern(), query.type())
                        .map(List::of)
                        .defaultIfEmpty(List.of());
        return summariesMono.map(summaries -> {
            ScanState state = new ScanState(KeyScanQuery.INITIAL_CURSOR);
            state.summaries.addAll(summaries);
            state.iterations = EXACT_LOOKUP_ITERATIONS;
            return state;
        });
    }

    private static KeyScanArgs buildScanArgs(KeyScanQuery query, int iteration) {
        int scanBatchLimit = isFilteredScan(query) && iteration > 0
                ? Math.max(query.count(), FILTERED_SCAN_BATCH_SIZE)
                : query.count();
        KeyScanArgs scanArgs = KeyScanArgs.Builder.matches(query.pattern()).limit(scanBatchLimit);
        if (query.type() != null) {
            scanArgs.type(query.type().value());
        }
        return scanArgs;
    }

    private static boolean isFilteredScan(KeyScanQuery query) {
        return !KeyScanQuery.DEFAULT_PATTERN.equals(query.pattern())
                || query.type() != null
                || StringUtils.isNotBlank(query.excludePattern());
    }

    private static Mono<ScanState> iterateScan(
            RedisReactiveCommands<String, String> commands,
            KeyScanQuery query,
            Predicate<String> excludePredicate,
            ScanState state) {
        KeyScanArgs scanArgs = buildScanArgs(query, state.iterations);
        return commands.scan(ScanCursor.of(state.cursor), scanArgs)
                .flatMap(cursorResult -> advanceState(commands, query.type(), excludePredicate, state, cursorResult))
                .flatMap(nextState -> shouldStopScan(nextState, query.count())
                        ? Mono.just(nextState)
                        : iterateScan(commands, query, excludePredicate, nextState));
    }

    private static Mono<ScanState> advanceState(
            RedisReactiveCommands<String, String> commands,
            RedisDataType expectedType,
            Predicate<String> excludePredicate,
            ScanState state,
            KeyScanCursor<String> cursorResult) {
        List<String> newKeys = new ArrayList<>();
        for (String key : cursorResult.getKeys()) {
            if (state.seenKeys.add(key) && !excludePredicate.test(key)) {
                newKeys.add(key);
            }
        }
        state.cursor = RedisKeyMetadataHelper.resolveNextCursor(cursorResult);
        state.iterations++;
        state.metadataFetches += newKeys.size();

        return Flux.fromIterable(newKeys)
                .flatMapSequential(
                        key -> fetchKeyMetadata(commands, key, expectedType),
                        METADATA_CONCURRENCY)
                .collectList()
                .map(batchSummaries -> {
                    state.summaries.addAll(batchSummaries);
                    return state;
                });
    }

    private static boolean shouldStopScan(ScanState state, int targetCount) {
        return !state.hasMore()
                || state.summaries.size() >= targetCount
                || state.iterations >= MAX_SCAN_ITERATIONS
                || state.metadataFetches >= MAX_METADATA_FETCHES_PER_SCAN;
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
        return Mono.just(new RedisKeySummary(
                key, resolvedType.value(), RedisKeyMetadataHelper.convertPttlToSeconds(pttlMs)));
    }

    static long convertPttlToSeconds(long pttlMs) {
        return RedisKeyMetadataHelper.convertPttlToSeconds(pttlMs);
    }

    private static final class ScanState {

        private final Set<String> seenKeys = new LinkedHashSet<>();
        private final List<RedisKeySummary> summaries = new ArrayList<>();
        private String cursor;
        private int iterations;
        private int metadataFetches;

        private ScanState(String initialCursor) {
            this.cursor = initialCursor;
        }

        private boolean hasMore() {
            return !KeyScanQuery.INITIAL_CURSOR.equals(cursor);
        }
    }
}
