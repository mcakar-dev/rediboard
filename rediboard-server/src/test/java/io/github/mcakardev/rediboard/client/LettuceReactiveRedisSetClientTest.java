package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.SetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.SetMembersWriteCommand;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.ValueScanCursor;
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
class LettuceReactiveRedisSetClientTest {

    private static final int DEFAULT_PORT = 6379;
    private static final ConnectionTarget TARGET =
            new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);
    private static final String SET_KEY = "user:1001:roles";
    private static final String CURSOR_11 = "11";
    private static final String CURSOR_22 = "22";

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    @Test
    @SuppressWarnings("unchecked")
    void givenSingleFinishedSetScanBatch_whenGetSetKey_thenReturnsSetKeyDetail() {
        LettuceReactiveRedisSetClient client = new LettuceReactiveRedisSetClient(connectionManager);
        KeyDetailQuery query = KeyDetailQuery.of(SET_KEY, false, KeyDetailQuery.INITIAL_CURSOR, 10, "*");
        ValueScanCursor<String> cursorResult =
                buildValueCursor(KeyDetailQuery.INITIAL_CURSOR, true, List.of("ADMIN", "USER"));

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(-1L)).when(reactiveCommands).pttl(SET_KEY);
        Mockito.doReturn(Mono.just(2L)).when(reactiveCommands).scard(SET_KEY);
        Mockito.doReturn(Flux.just(192L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doReturn(Mono.just(cursorResult))
                .when(reactiveCommands)
                .sscan(Mockito.eq(SET_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        RedisSetKeyDetail expected = new RedisSetKeyDetail(
                SET_KEY,
                "set",
                -1L,
                2L,
                192L,
                KeyDetailQuery.INITIAL_CURSOR,
                false,
                List.of("ADMIN", "USER"));

        StepVerifier.create(client.getSetKey(TARGET, query))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();
        Mockito.verify(reactiveCommands, Mockito.never()).type(Mockito.anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenMultipleBatchesAndSparseIterations_whenGetSetKey_thenStopsAtTargetCountOrMaxIterations() {
        LettuceReactiveRedisSetClient client = new LettuceReactiveRedisSetClient(connectionManager);
        KeyDetailQuery countQuery = KeyDetailQuery.of(SET_KEY, false, KeyDetailQuery.INITIAL_CURSOR, 2, "A*");
        ValueScanCursor<String> batch1 = buildValueCursor(CURSOR_11, false, List.of("ADMIN"));
        ValueScanCursor<String> batch2 = buildValueCursor(CURSOR_22, false, List.of("ADMIN", "AUDITOR"));

        AtomicInteger sscanCalls = new AtomicInteger();
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(60_000L)).when(reactiveCommands).pttl(SET_KEY);
        Mockito.doReturn(Mono.just(5L)).when(reactiveCommands).scard(SET_KEY);
        Mockito.doReturn(Flux.just(128L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doAnswer(inv -> Mono.just(sscanCalls.incrementAndGet() == 1 ? batch1 : batch2))
                .when(reactiveCommands)
                .sscan(Mockito.eq(SET_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getSetKey(TARGET, countQuery))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.cursor()).isEqualTo(CURSOR_22);
                    Assertions.assertThat(actual.hasMore()).isTrue();
                    Assertions.assertThat(actual.value()).containsExactly("ADMIN", "AUDITOR");
                })
                .verifyComplete();
        Assertions.assertThat(sscanCalls.get()).isEqualTo(2);

        AtomicInteger sparseCalls = new AtomicInteger();
        ValueScanCursor<String> emptyBatch = buildValueCursor(CURSOR_11, false, List.of());
        Mockito.doAnswer(inv -> {
                    sparseCalls.incrementAndGet();
                    return Mono.just(emptyBatch);
                })
                .when(reactiveCommands)
                .sscan(Mockito.eq(SET_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getSetKey(TARGET, countQuery))
                .assertNext(actual -> Assertions.assertThat(actual.value()).isEmpty())
                .verifyComplete();
        Assertions.assertThat(sparseCalls.get()).isEqualTo(LettuceReactiveRedisSetClient.MAX_SCAN_ITERATIONS);

        String fourMbMember = "m".repeat((int) RedisKeyMetadataHelper.MAX_COLLECTION_PAGE_BYTES);
        ValueScanCursor<String> byteCapBatch = buildValueCursor(CURSOR_11, false, List.of(fourMbMember));
        Mockito.doReturn(Mono.just(byteCapBatch))
                .when(reactiveCommands)
                .sscan(Mockito.eq(SET_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getSetKey(TARGET, KeyDetailQuery.of(SET_KEY, false, "0", 50, "*")))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.hasMore()).isTrue();
                    Assertions.assertThat(actual.value()).hasSize(1);
                })
                .verifyComplete();
    }

    @Test
    void givenValidOrWrongTypeKey_whenAddAndRemoveMember_thenExecutesSaddAndSremOrFailsValidation() {
        LettuceReactiveRedisSetClient client = new LettuceReactiveRedisSetClient(connectionManager);
        SetMembersWriteCommand addCommand = new SetMembersWriteCommand(SET_KEY, List.of("ADMIN", "OPERATOR"));
        SetMemberRemoveCommand removeCommand = new SetMemberRemoveCommand(SET_KEY, "OPERATOR");

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("set")).when(reactiveCommands).type(SET_KEY);
        Mockito.doReturn(Mono.just(2L)).when(reactiveCommands).sadd(SET_KEY, "ADMIN", "OPERATOR");
        Mockito.doReturn(Mono.just(1L)).when(reactiveCommands).srem(SET_KEY, "OPERATOR");

        CollectionMutationResult expectedAdd = new CollectionMutationResult(SET_KEY, 2L);
        CollectionMutationResult expectedRemove = new CollectionMutationResult(SET_KEY, 1L);

        StepVerifier.create(client.addMembers(TARGET, addCommand))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedAdd))
                .verifyComplete();
        StepVerifier.create(client.removeMember(TARGET, removeCommand))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedRemove))
                .verifyComplete();

        Mockito.doReturn(Mono.just("hash")).when(reactiveCommands).type(SET_KEY);
        StepVerifier.create(client.addMembers(TARGET, addCommand))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("only 'set' keys are supported"))
                .verify();

        Mockito.doReturn(Mono.just("none")).when(reactiveCommands).type(SET_KEY);
        StepVerifier.create(client.removeMember(TARGET, removeCommand))
                .expectError(KeyNotFoundException.class)
                .verify();
    }

    private static ValueScanCursor<String> buildValueCursor(
            String cursor, boolean finished, List<String> values) {
        ValueScanCursor<String> scanCursor = new ValueScanCursor<>();
        scanCursor.setCursor(cursor);
        scanCursor.setFinished(finished);
        scanCursor.getValues().addAll(values);
        return scanCursor;
    }
}
