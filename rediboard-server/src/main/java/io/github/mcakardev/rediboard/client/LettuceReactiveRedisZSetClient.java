package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisZSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.ScoredMember;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberWriteCommand;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.ScoredValue;
import io.lettuce.core.ScoredValueScanCursor;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisZSetClient implements ReactiveRedisZSetClient {

    static final int MAX_SCAN_ITERATIONS = RedisKeyMetadataHelper.MAX_SCAN_ITERATIONS;
    private static final long DEFAULT_METRIC_ZERO = RedisKeyMetadataHelper.DEFAULT_METRIC_ZERO;
    private static final long UPSERT_AFFECTED_COUNT = 1L;

    private final RedisConnectionManager connectionManager;

    @Override
    public Mono<RedisZSetKeyDetail> getZSetKey(ConnectionTarget target, KeyDetailQuery query) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> fetchZSetKeyDetail(commands, query));
    }

    @Override
    public Mono<CollectionMutationResult> upsertMember(
            ConnectionTarget target, ZSetMemberWriteCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.ZSET)
                        .then(Mono.defer(() -> commands.zadd(command.key(), command.score(), command.member())))
                        .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                        .map(ignored -> new CollectionMutationResult(command.key(), UPSERT_AFFECTED_COUNT)));
    }

    @Override
    public Mono<CollectionMutationResult> removeMember(
            ConnectionTarget target, ZSetMemberRemoveCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.ZSET)
                        .then(Mono.defer(() -> commands.zrem(command.key(), command.member())))
                        .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                        .map(removedCount -> new CollectionMutationResult(command.key(), removedCount)));
    }

    private static Mono<RedisZSetKeyDetail> fetchZSetKeyDetail(
            RedisReactiveCommands<String, String> commands, KeyDetailQuery query) {
        return Mono.defer(() -> {
            String key = query.key();
            Mono<Long> ttlSecondsMono = RedisKeyMetadataHelper.fetchPttlSeconds(commands, key);
            Mono<Long> cardinalityMono = commands.zcard(key).defaultIfEmpty(DEFAULT_METRIC_ZERO);
            Mono<Long> memoryUsageMono = RedisKeyMetadataHelper.fetchMemoryUsage(commands, key);
            ScanArgs scanArgs = RedisKeyMetadataHelper.buildPatternScanArgs(query.pattern(), query.count());
            ZSetScanState initialState = new ZSetScanState(query.cursor());
            Mono<ZSetScanState> scanMono =
                    iterateZSetScan(commands, key, scanArgs, query.count(), initialState);

            return Mono.zip(ttlSecondsMono, cardinalityMono, memoryUsageMono, scanMono)
                    .map(tuple -> {
                        ZSetScanState finalState = tuple.getT4();
                        RedisKeyMetadataHelper.verifyHardPageByteLimit(key, finalState.accumulatedBytes);
                        return new RedisZSetKeyDetail(
                                key,
                                RedisDataType.ZSET.value(),
                                tuple.getT1(),
                                tuple.getT2(),
                                tuple.getT3(),
                                finalState.cursor,
                                finalState.hasMore(),
                                toScoredMemberList(finalState.scoredMembers));
                    });
        });
    }

    private static Mono<ZSetScanState> iterateZSetScan(
            RedisReactiveCommands<String, String> commands,
            String key,
            ScanArgs scanArgs,
            int targetCount,
            ZSetScanState state) {
        return commands.zscan(key, ScanCursor.of(state.cursor), scanArgs)
                .map(cursorResult -> advanceZSetState(state, cursorResult))
                .flatMap(nextState -> shouldStopZSetScan(nextState, targetCount)
                        ? Mono.just(nextState)
                        : iterateZSetScan(commands, key, scanArgs, targetCount, nextState));
    }

    private static ZSetScanState advanceZSetState(
            ZSetScanState state, ScoredValueScanCursor<String> cursorResult) {
        for (ScoredValue<String> scoredValue : cursorResult.getValues()) {
            Double previousScore = state.scoredMembers.put(scoredValue.getValue(), scoredValue.getScore());
            if (previousScore == null) {
                state.accumulatedBytes += RedisKeyMetadataHelper.utf8ByteLength(scoredValue.getValue());
            }
        }
        state.cursor = RedisKeyMetadataHelper.resolveNextCursor(cursorResult);
        state.iterations++;
        return state;
    }

    private static boolean shouldStopZSetScan(ZSetScanState state, int targetCount) {
        return !state.hasMore()
                || state.scoredMembers.size() >= targetCount
                || state.iterations >= MAX_SCAN_ITERATIONS
                || state.accumulatedBytes >= RedisKeyMetadataHelper.MAX_COLLECTION_PAGE_BYTES;
    }

    private static List<ScoredMember> toScoredMemberList(Map<String, Double> scoredMembers) {
        List<ScoredMember> result = new ArrayList<>(scoredMembers.size());
        for (Map.Entry<String, Double> entry : scoredMembers.entrySet()) {
            result.add(new ScoredMember(entry.getKey(), entry.getValue()));
        }
        return result;
    }

    private static final class ZSetScanState {

        private final Map<String, Double> scoredMembers = new LinkedHashMap<>();
        private String cursor;
        private int iterations;
        private long accumulatedBytes;

        private ZSetScanState(String initialCursor) {
            this.cursor = initialCursor;
        }

        private boolean hasMore() {
            return !KeyDetailQuery.INITIAL_CURSOR.equals(cursor);
        }
    }
}
