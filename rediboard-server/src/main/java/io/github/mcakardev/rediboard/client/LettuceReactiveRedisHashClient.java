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
import java.util.Collections;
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
        return Mono.defer(() -> {
            String key = query.key();
            Mono<Long> ttlSecondsMono = RedisKeyMetadataHelper.fetchPttlSeconds(commands, key);
            Mono<Long> fieldCountMono = commands.hlen(key).defaultIfEmpty(DEFAULT_METRIC_ZERO);
            Mono<Long> memoryUsageMono = RedisKeyMetadataHelper.fetchMemoryUsage(commands, key);
            ScanArgs scanArgs = RedisKeyMetadataHelper.buildPatternScanArgs(query.pattern(), query.count());
            HashScanState initialState = new HashScanState(query.cursor());
            Mono<HashScanState> scanMono =
                    iterateHashScan(commands, key, scanArgs, query.count(), initialState);

            return Mono.zip(ttlSecondsMono, fieldCountMono, memoryUsageMono, scanMono)
                    .map(tuple -> {
                        HashScanState finalState = tuple.getT4();
                        RedisKeyMetadataHelper.verifyHardPageByteLimit(key, finalState.accumulatedBytes);
                        return new RedisHashKeyDetail(
                                key,
                                RedisDataType.HASH.value(),
                                tuple.getT1(),
                                tuple.getT2(),
                                tuple.getT3(),
                                finalState.cursor,
                                finalState.hasMore(),
                                Collections.unmodifiableMap(finalState.entries));
                    });
        });
    }

    private static Mono<HashScanState> iterateHashScan(
            RedisReactiveCommands<String, String> commands,
            String key,
            ScanArgs scanArgs,
            int targetCount,
            HashScanState state) {
        return commands.hscan(key, ScanCursor.of(state.cursor), scanArgs)
                .map(cursorResult -> advanceHashState(state, cursorResult))
                .flatMap(nextState -> shouldStopHashScan(nextState, targetCount)
                        ? Mono.just(nextState)
                        : iterateHashScan(commands, key, scanArgs, targetCount, nextState));
    }

    private static HashScanState advanceHashState(
            HashScanState state, MapScanCursor<String, String> cursorResult) {
        for (Map.Entry<String, String> entry : cursorResult.getMap().entrySet()) {
            String previousValue = state.entries.put(entry.getKey(), entry.getValue());
            long valueBytes = RedisKeyMetadataHelper.utf8ByteLength(entry.getValue());
            if (previousValue == null) {
                state.accumulatedBytes += RedisKeyMetadataHelper.utf8ByteLength(entry.getKey()) + valueBytes;
            } else {
                state.accumulatedBytes += valueBytes - RedisKeyMetadataHelper.utf8ByteLength(previousValue);
            }
        }
        state.cursor = RedisKeyMetadataHelper.resolveNextCursor(cursorResult);
        state.iterations++;
        return state;
    }

    private static boolean shouldStopHashScan(HashScanState state, int targetCount) {
        return !state.hasMore()
                || state.entries.size() >= targetCount
                || state.iterations >= MAX_SCAN_ITERATIONS
                || state.accumulatedBytes >= RedisKeyMetadataHelper.MAX_COLLECTION_PAGE_BYTES;
    }

    private static final class HashScanState {

        private final Map<String, String> entries = new LinkedHashMap<>();
        private String cursor;
        private int iterations;
        private long accumulatedBytes;

        private HashScanState(String initialCursor) {
            this.cursor = initialCursor;
        }

        private boolean hasMore() {
            return !KeyDetailQuery.INITIAL_CURSOR.equals(cursor);
        }
    }
}
