package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.lettuce.core.KeyScanCursor;
import io.lettuce.core.KeyScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisKeyClient implements ReactiveRedisKeyClient {

    static final int MAX_SCAN_ITERATIONS = 20;
    private static final long DEFAULT_DB_SIZE = 0L;
    private static final long NO_TTL = -1L;
    private static final long MILLIS_PER_SECOND = 1_000L;

    private final RedisConnectionManager connectionManager;

    @Override
    public Mono<KeyScanPage> scanKeys(ConnectionTarget target, KeyScanQuery query) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> executeAdaptiveScan(commands, query));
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
