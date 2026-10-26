package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.HashFieldDeleteCommand;
import io.github.mcakardev.rediboard.model.domain.HashFieldWriteCommand;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisHashKeyDetail;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.lettuce.core.MapScanCursor;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisHashClient implements ReactiveRedisHashClient {

    static final int MAX_SCAN_ITERATIONS = RedisKeyMetadataHelper.MAX_SCAN_ITERATIONS;
    private static final long DEFAULT_METRIC_ZERO = RedisKeyMetadataHelper.DEFAULT_METRIC_ZERO;
    private static final long UPSERT_AFFECTED_COUNT = 1L;

    private final RedisConnectionManager connectionManager;

    @Override
    public Mono<RedisHashKeyDetail> getHashKey(ConnectionTarget target, KeyDetailQuery query) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> fetchHashKeyDetail(commands, query));
    }

    @Override
    public Mono<CollectionMutationResult> upsertField(ConnectionTarget target, HashFieldWriteCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.HASH)
                        .then(Mono.defer(() -> commands.hset(command.key(), command.field(), command.value())))
                        .defaultIfEmpty(false)
                        .map(ignored -> new CollectionMutationResult(command.key(), UPSERT_AFFECTED_COUNT)));
    }

    @Override
    public Mono<CollectionMutationResult> deleteField(ConnectionTarget target, HashFieldDeleteCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.HASH)
                        .then(Mono.defer(() -> commands.hdel(command.key(), command.field())))
                        .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                        .map(removedCount -> new CollectionMutationResult(command.key(), removedCount)));
    }

    private static Mono<RedisHashKeyDetail> fetchHashKeyDetail(
            RedisReactiveCommands<String, String> commands, KeyDetailQuery query) {
        String key = query.key();
        Mono<Long> ttlSecondsMono = RedisKeyMetadataHelper.fetchPttlSeconds(commands, key);
        Mono<Long> fieldCountMono = commands.hlen(key).defaultIfEmpty(DEFAULT_METRIC_ZERO);
        Mono<Long> memoryUsageMono = RedisKeyMetadataHelper.fetchMemoryUsage(commands, key);
        ScanArgs scanArgs = RedisKeyMetadataHelper.buildPatternScanArgs(query.pattern(), query.count());
        HashScanAccumulator initialState = new HashScanAccumulator(query.cursor(), Map.of(), 0);
        Mono<HashScanAccumulator> scanMono =
                iterateHashScan(commands, key, scanArgs, query.count(), initialState);

        return Mono.zip(ttlSecondsMono, fieldCountMono, memoryUsageMono, scanMono)
                .map(tuple -> new RedisHashKeyDetail(
                        key,
                        RedisDataType.HASH.value(),
                        tuple.getT1(),
                        tuple.getT2(),
                        tuple.getT3(),
                        tuple.getT4().cursor(),
                        tuple.getT4().hasMore(),
                        tuple.getT4().entries()));
    }

    private static Mono<HashScanAccumulator> iterateHashScan(
            RedisReactiveCommands<String, String> commands,
            String key,
            ScanArgs scanArgs,
            int targetCount,
            HashScanAccumulator state) {
        return commands.hscan(key, ScanCursor.of(state.cursor()), scanArgs)
                .map(cursorResult -> advanceHashState(state, cursorResult))
                .flatMap(nextState -> shouldStopHashScan(nextState, targetCount)
                        ? Mono.just(nextState)
                        : iterateHashScan(commands, key, scanArgs, targetCount, nextState));
    }

    private static HashScanAccumulator advanceHashState(
            HashScanAccumulator state, MapScanCursor<String, String> cursorResult) {
        Map<String, String> updatedEntries = new LinkedHashMap<>(state.entries());
        updatedEntries.putAll(cursorResult.getMap());
        String nextCursor = RedisKeyMetadataHelper.resolveNextCursor(cursorResult);
        return new HashScanAccumulator(nextCursor, updatedEntries, state.iterations() + 1);
    }

    private static boolean shouldStopHashScan(HashScanAccumulator state, int targetCount) {
        return !state.hasMore()
                || state.entries().size() >= targetCount
                || state.iterations() >= MAX_SCAN_ITERATIONS;
    }

    private record HashScanAccumulator(
            String cursor,
            Map<String, String> entries,
            int iterations) {

        boolean hasMore() {
            return !KeyDetailQuery.INITIAL_CURSOR.equals(cursor);
        }
    }
}
