package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.SetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.SetMembersWriteCommand;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.ValueScanCursor;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisSetClient implements ReactiveRedisSetClient {

    static final int MAX_SCAN_ITERATIONS = RedisKeyMetadataHelper.MAX_SCAN_ITERATIONS;
    private static final long DEFAULT_METRIC_ZERO = RedisKeyMetadataHelper.DEFAULT_METRIC_ZERO;

    private final RedisConnectionManager connectionManager;

    @Override
    public Mono<RedisSetKeyDetail> getSetKey(ConnectionTarget target, KeyDetailQuery query) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> fetchSetKeyDetail(commands, query));
    }

    @Override
    public Mono<CollectionMutationResult> addMembers(ConnectionTarget target, SetMembersWriteCommand command) {
        String[] memberArray = command.members().toArray(String[]::new);
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.SET)
                        .then(Mono.defer(() -> commands.sadd(command.key(), memberArray)))
                        .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                        .map(addedCount -> new CollectionMutationResult(command.key(), addedCount)));
    }

    @Override
    public Mono<CollectionMutationResult> removeMember(ConnectionTarget target, SetMemberRemoveCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.SET)
                        .then(Mono.defer(() -> commands.srem(command.key(), command.member())))
                        .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                        .map(removedCount -> new CollectionMutationResult(command.key(), removedCount)));
    }

    private static Mono<RedisSetKeyDetail> fetchSetKeyDetail(
            RedisReactiveCommands<String, String> commands, KeyDetailQuery query) {
        return Mono.defer(() -> {
            String key = query.key();
            Mono<Long> ttlSecondsMono = RedisKeyMetadataHelper.fetchPttlSeconds(commands, key);
            Mono<Long> cardinalityMono = commands.scard(key).defaultIfEmpty(DEFAULT_METRIC_ZERO);
            Mono<Long> memoryUsageMono = RedisKeyMetadataHelper.fetchMemoryUsage(commands, key);
            ScanArgs scanArgs = RedisKeyMetadataHelper.buildPatternScanArgs(query.pattern(), query.count());
            SetScanState initialState = new SetScanState(query.cursor());
            Mono<SetScanState> scanMono =
                    iterateSetScan(commands, key, scanArgs, query.count(), initialState);

            return Mono.zip(ttlSecondsMono, cardinalityMono, memoryUsageMono, scanMono)
                    .map(tuple -> {
                        SetScanState finalState = tuple.getT4();
                        RedisKeyMetadataHelper.verifyHardPageByteLimit(key, finalState.accumulatedBytes);
                        return new RedisSetKeyDetail(
                                key,
                                RedisDataType.SET.value(),
                                tuple.getT1(),
                                tuple.getT2(),
                                tuple.getT3(),
                                finalState.cursor,
                                finalState.hasMore(),
                                List.copyOf(finalState.members));
                    });
        });
    }

    private static Mono<SetScanState> iterateSetScan(
            RedisReactiveCommands<String, String> commands,
            String key,
            ScanArgs scanArgs,
            int targetCount,
            SetScanState state) {
        return commands.sscan(key, ScanCursor.of(state.cursor), scanArgs)
                .map(cursorResult -> advanceSetState(state, cursorResult))
                .flatMap(nextState -> shouldStopSetScan(nextState, targetCount)
                        ? Mono.just(nextState)
                        : iterateSetScan(commands, key, scanArgs, targetCount, nextState));
    }

    private static SetScanState advanceSetState(
            SetScanState state, ValueScanCursor<String> cursorResult) {
        for (String member : cursorResult.getValues()) {
            if (state.members.add(member)) {
                state.accumulatedBytes += RedisKeyMetadataHelper.utf8ByteLength(member);
            }
        }
        state.cursor = RedisKeyMetadataHelper.resolveNextCursor(cursorResult);
        state.iterations++;
        return state;
    }

    private static boolean shouldStopSetScan(SetScanState state, int targetCount) {
        return !state.hasMore()
                || state.members.size() >= targetCount
                || state.iterations >= MAX_SCAN_ITERATIONS
                || state.accumulatedBytes >= RedisKeyMetadataHelper.MAX_COLLECTION_PAGE_BYTES;
    }

    private static final class SetScanState {

        private final Set<String> members = new LinkedHashSet<>();
        private String cursor;
        private int iterations;
        private long accumulatedBytes;

        private SetScanState(String initialCursor) {
            this.cursor = initialCursor;
        }

        private boolean hasMore() {
            return !KeyDetailQuery.INITIAL_CURSOR.equals(cursor);
        }
    }
}
