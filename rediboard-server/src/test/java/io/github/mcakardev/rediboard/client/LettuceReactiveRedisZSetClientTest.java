package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisZSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.ScoredMember;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberWriteCommand;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.ScoredValue;
import io.lettuce.core.ScoredValueScanCursor;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import io.lettuce.core.output.CommandOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.CommandType;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class LettuceReactiveRedisZSetClientTest {

    private static final int DEFAULT_PORT = 6379;
    private static final ConnectionTarget TARGET =
            new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);
    private static final String ZSET_KEY = "leaderboard:global";
    private static final String CURSOR_14 = "14";
    private static final String CURSOR_29 = "29";
    private static final int THREE_MB_BYTES = 3_000_000;
    private static final int DUPLICATE_SCAN_TARGET_COUNT = 10;

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    @Test
    @SuppressWarnings("unchecked")
    void givenSingleFinishedZSetScanBatch_whenGetZSetKey_thenReturnsZSetKeyDetail() {
        LettuceReactiveRedisZSetClient client = new LettuceReactiveRedisZSetClient(connectionManager);
        KeyDetailQuery query = KeyDetailQuery.of(ZSET_KEY, false, KeyDetailQuery.INITIAL_CURSOR, 10, "*");
        ScoredValueScanCursor<String> cursorResult = buildScoredCursor(
                KeyDetailQuery.INITIAL_CURSOR,
                true,
                List.of(ScoredValue.just(10.5, "alice"), ScoredValue.just(25.0, "bob")));

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(-1L)).when(reactiveCommands).pttl(ZSET_KEY);
        Mockito.doReturn(Mono.just(2L)).when(reactiveCommands).zcard(ZSET_KEY);
        Mockito.doReturn(Flux.just(224L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doReturn(Mono.just(cursorResult))
                .when(reactiveCommands)
                .zscan(Mockito.eq(ZSET_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        RedisZSetKeyDetail expected = new RedisZSetKeyDetail(
                ZSET_KEY,
                "zset",
                -1L,
                2L,
                224L,
                KeyDetailQuery.INITIAL_CURSOR,
                false,
                List.of(new ScoredMember("alice", 10.5), new ScoredMember("bob", 25.0)));

        StepVerifier.create(client.getZSetKey(TARGET, query))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();

        Mockito.verify(reactiveCommands, Mockito.never()).type(Mockito.anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenMultipleBatchesAndSparseIterations_whenGetZSetKey_thenStopsAtTargetCountOrMaxIterations() {
        LettuceReactiveRedisZSetClient client = new LettuceReactiveRedisZSetClient(connectionManager);
        KeyDetailQuery countQuery = KeyDetailQuery.of(ZSET_KEY, false, KeyDetailQuery.INITIAL_CURSOR, 2, "p*");
        ScoredValueScanCursor<String> batch1 =
                buildScoredCursor(CURSOR_14, false, List.of(ScoredValue.just(10.0, "p1")));
        ScoredValueScanCursor<String> batch2 = buildScoredCursor(
                CURSOR_29, false, List.of(ScoredValue.just(15.0, "p1"), ScoredValue.just(20.0, "p2")));

        AtomicInteger zscanCalls = new AtomicInteger();
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(60_000L)).when(reactiveCommands).pttl(ZSET_KEY);
        Mockito.doReturn(Mono.just(5L)).when(reactiveCommands).zcard(ZSET_KEY);
        Mockito.doReturn(Flux.just(128L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doAnswer(inv -> Mono.just(zscanCalls.incrementAndGet() == 1 ? batch1 : batch2))
                .when(reactiveCommands)
                .zscan(Mockito.eq(ZSET_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getZSetKey(TARGET, countQuery))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.cursor()).isEqualTo(CURSOR_29);
                    Assertions.assertThat(actual.hasMore()).isTrue();
                    Assertions.assertThat(actual.value())
                            .containsExactly(new ScoredMember("p1", 15.0), new ScoredMember("p2", 20.0));
                })
                .verifyComplete();
        Assertions.assertThat(zscanCalls.get()).isEqualTo(2);

        AtomicInteger sparseCalls = new AtomicInteger();
        ScoredValueScanCursor<String> emptyBatch = buildScoredCursor(CURSOR_14, false, List.of());
        Mockito.doAnswer(inv -> {
                    sparseCalls.incrementAndGet();
                    return Mono.just(emptyBatch);
                })
                .when(reactiveCommands)
                .zscan(Mockito.eq(ZSET_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getZSetKey(TARGET, countQuery))
                .assertNext(actual -> Assertions.assertThat(actual.value()).isEmpty())
                .verifyComplete();
        Assertions.assertThat(sparseCalls.get()).isEqualTo(LettuceReactiveRedisZSetClient.MAX_SCAN_ITERATIONS);

        String fourMbMember = "z".repeat((int) RedisKeyMetadataHelper.MAX_COLLECTION_PAGE_BYTES);
        ScoredValueScanCursor<String> byteCapBatch =
                buildScoredCursor(CURSOR_14, false, List.of(ScoredValue.just(1.0, fourMbMember)));
        Mockito.doReturn(Mono.just(byteCapBatch))
                .when(reactiveCommands)
                .zscan(Mockito.eq(ZSET_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getZSetKey(TARGET, KeyDetailQuery.of(ZSET_KEY, false, "0", 50, "*")))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.hasMore()).isTrue();
                    Assertions.assertThat(actual.value()).hasSize(1);
                })
                .verifyComplete();
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenDuplicateZSetMemberAcrossBatches_whenGetZSetKey_thenDoesNotDoubleCountAccumulatedBytes() {
        LettuceReactiveRedisZSetClient client = new LettuceReactiveRedisZSetClient(connectionManager);
        KeyDetailQuery query = KeyDetailQuery.of(
                ZSET_KEY, false, KeyDetailQuery.INITIAL_CURSOR, DUPLICATE_SCAN_TARGET_COUNT, "*");
        String largeMember = "m".repeat(THREE_MB_BYTES);

        ScoredValueScanCursor<String> batch1 =
                buildScoredCursor(CURSOR_14, false, List.of(ScoredValue.just(1.0, largeMember)));
        ScoredValueScanCursor<String> batch2 = buildScoredCursor(
                CURSOR_29, false, List.of(ScoredValue.just(2.0, largeMember), ScoredValue.just(3.0, "p2")));
        ScoredValueScanCursor<String> batch3 = buildScoredCursor(
                KeyDetailQuery.INITIAL_CURSOR, true, List.of(ScoredValue.just(4.0, "p3")));

        AtomicInteger zscanCalls = new AtomicInteger();
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(-1L)).when(reactiveCommands).pttl(ZSET_KEY);
        Mockito.doReturn(Mono.just(3L)).when(reactiveCommands).zcard(ZSET_KEY);
        Mockito.doReturn(Flux.just(3_100_000L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doAnswer(inv -> {
                    int call = zscanCalls.incrementAndGet();
                    if (call == 1) {
                        return Mono.just(batch1);
                    }
                    return Mono.just(call == 2 ? batch2 : batch3);
                })
                .when(reactiveCommands)
                .zscan(Mockito.eq(ZSET_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getZSetKey(TARGET, query))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.hasMore()).isFalse();
                    Assertions.assertThat(actual.value())
                            .containsExactly(
                                    new ScoredMember(largeMember, 2.0),
                                    new ScoredMember("p2", 3.0),
                                    new ScoredMember("p3", 4.0));
                })
                .verifyComplete();
        Assertions.assertThat(zscanCalls.get()).isEqualTo(3);
    }

    @Test
    void givenValidOrWrongTypeKey_whenUpsertAndRemoveMember_thenExecutesZaddAndZremOrFailsValidation() {
        LettuceReactiveRedisZSetClient client = new LettuceReactiveRedisZSetClient(connectionManager);
        ZSetMemberWriteCommand upsertCommand = new ZSetMemberWriteCommand(ZSET_KEY, "alice", 100.0);
        ZSetMemberRemoveCommand removeCommand = new ZSetMemberRemoveCommand(ZSET_KEY, "alice");

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("zset")).when(reactiveCommands).type(ZSET_KEY);
        Mockito.doReturn(Mono.just(1L)).when(reactiveCommands).zadd(ZSET_KEY, 100.0, "alice");
        Mockito.doReturn(Mono.just(1L)).when(reactiveCommands).zrem(ZSET_KEY, "alice");

        CollectionMutationResult expectedResult = new CollectionMutationResult(ZSET_KEY, 1L);

        StepVerifier.create(client.upsertMember(TARGET, upsertCommand))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();
        StepVerifier.create(client.removeMember(TARGET, removeCommand))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();

        Mockito.doReturn(Mono.just("string")).when(reactiveCommands).type(ZSET_KEY);
        StepVerifier.create(client.upsertMember(TARGET, upsertCommand))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("only 'zset' keys are supported"))
                .verify();

        Mockito.doReturn(Mono.just("none")).when(reactiveCommands).type(ZSET_KEY);
        StepVerifier.create(client.removeMember(TARGET, removeCommand))
                .expectError(KeyNotFoundException.class)
                .verify();
    }

    private static ScoredValueScanCursor<String> buildScoredCursor(
            String cursor, boolean finished, List<ScoredValue<String>> values) {
        ScoredValueScanCursor<String> scanCursor = new ScoredValueScanCursor<>();
        scanCursor.setCursor(cursor);
        scanCursor.setFinished(finished);
        scanCursor.getValues().addAll(values);
        return scanCursor;
    }
}
