package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.HashFieldDeleteCommand;
import io.github.mcakardev.rediboard.model.domain.HashFieldWriteCommand;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisHashKeyDetail;
import io.lettuce.core.MapScanCursor;
import io.lettuce.core.ScanArgs;
import io.lettuce.core.ScanCursor;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import io.lettuce.core.output.CommandOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.CommandType;
import java.util.Map;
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
class LettuceReactiveRedisHashClientTest {

    private static final int DEFAULT_PORT = 6379;
    private static final ConnectionTarget TARGET =
            new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);
    private static final String HASH_KEY = "user:1001:profile";
    private static final String CURSOR_19 = "19";
    private static final String CURSOR_31 = "31";
    private static final int THREE_MB_BYTES = 3_000_000;
    private static final int DUPLICATE_SCAN_TARGET_COUNT = 10;

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    @Test
    @SuppressWarnings("unchecked")
    void givenSingleFinishedHashScanBatch_whenGetHashKey_thenReturnsHashKeyDetail() {
        LettuceReactiveRedisHashClient client = new LettuceReactiveRedisHashClient(connectionManager);
        KeyDetailQuery query = KeyDetailQuery.of(HASH_KEY, false, KeyDetailQuery.INITIAL_CURSOR, 10, "*");
        MapScanCursor<String, String> cursorResult =
                buildMapCursor(KeyDetailQuery.INITIAL_CURSOR, true, Map.of("name", "Alice", "role", "ADMIN"));

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(-1L)).when(reactiveCommands).pttl(HASH_KEY);
        Mockito.doReturn(Mono.just(2L)).when(reactiveCommands).hlen(HASH_KEY);
        Mockito.doReturn(Flux.just(256L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doReturn(Mono.just(cursorResult))
                .when(reactiveCommands)
                .hscan(Mockito.eq(HASH_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        RedisHashKeyDetail expected = new RedisHashKeyDetail(
                HASH_KEY,
                "hash",
                -1L,
                2L,
                256L,
                KeyDetailQuery.INITIAL_CURSOR,
                false,
                Map.of("name", "Alice", "role", "ADMIN"));

        StepVerifier.create(client.getHashKey(TARGET, query))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();
        Mockito.verify(reactiveCommands, Mockito.never()).type(Mockito.anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenMultipleBatchesAndSparseIterations_whenGetHashKey_thenStopsAtTargetCountOrMaxIterations() {
        LettuceReactiveRedisHashClient client = new LettuceReactiveRedisHashClient(connectionManager);
        KeyDetailQuery countQuery = KeyDetailQuery.of(HASH_KEY, false, KeyDetailQuery.INITIAL_CURSOR, 2, "user*");
        MapScanCursor<String, String> batch1 = buildMapCursor(CURSOR_19, false, Map.of("f1", "v1"));
        MapScanCursor<String, String> batch2 = buildMapCursor(CURSOR_31, false, Map.of("f2", "v2"));

        AtomicInteger hscanCalls = new AtomicInteger();
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(120_000L)).when(reactiveCommands).pttl(HASH_KEY);
        Mockito.doReturn(Mono.just(10L)).when(reactiveCommands).hlen(HASH_KEY);
        Mockito.doReturn(Flux.just(128L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doAnswer(inv -> Mono.just(hscanCalls.incrementAndGet() == 1 ? batch1 : batch2))
                .when(reactiveCommands)
                .hscan(Mockito.eq(HASH_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getHashKey(TARGET, countQuery))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.cursor()).isEqualTo(CURSOR_31);
                    Assertions.assertThat(actual.hasMore()).isTrue();
                    Assertions.assertThat(actual.value()).containsEntry("f1", "v1").containsEntry("f2", "v2");
                })
                .verifyComplete();
        Assertions.assertThat(hscanCalls.get()).isEqualTo(2);

        AtomicInteger sparseCalls = new AtomicInteger();
        MapScanCursor<String, String> emptyBatch = buildMapCursor(CURSOR_19, false, Map.of());
        Mockito.doAnswer(inv -> {
                    sparseCalls.incrementAndGet();
                    return Mono.just(emptyBatch);
                })
                .when(reactiveCommands)
                .hscan(Mockito.eq(HASH_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getHashKey(TARGET, countQuery))
                .assertNext(actual -> Assertions.assertThat(actual.value()).isEmpty())
                .verifyComplete();
        Assertions.assertThat(sparseCalls.get()).isEqualTo(LettuceReactiveRedisHashClient.MAX_SCAN_ITERATIONS);

        String fourMbValue = "v".repeat((int) RedisKeyMetadataHelper.MAX_COLLECTION_PAGE_BYTES);
        MapScanCursor<String, String> byteCapBatch = buildMapCursor(CURSOR_19, false, Map.of("huge", fourMbValue));
        Mockito.doReturn(Mono.just(byteCapBatch))
                .when(reactiveCommands)
                .hscan(Mockito.eq(HASH_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getHashKey(TARGET, KeyDetailQuery.of(HASH_KEY, false, "0", 50, "*")))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.hasMore()).isTrue();
                    Assertions.assertThat(actual.value()).containsKey("huge");
                })
                .verifyComplete();
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenDuplicateHashFieldAcrossBatches_whenGetHashKey_thenDoesNotDoubleCountAccumulatedBytes() {
        LettuceReactiveRedisHashClient client = new LettuceReactiveRedisHashClient(connectionManager);
        KeyDetailQuery query = KeyDetailQuery.of(
                HASH_KEY, false, KeyDetailQuery.INITIAL_CURSOR, DUPLICATE_SCAN_TARGET_COUNT, "*");
        String initialLargeValue = "a".repeat(THREE_MB_BYTES);
        String updatedLargeValue = "b".repeat(THREE_MB_BYTES);

        MapScanCursor<String, String> batch1 =
                buildMapCursor(CURSOR_19, false, Map.of("large", initialLargeValue));
        MapScanCursor<String, String> batch2 =
                buildMapCursor(CURSOR_31, false, Map.of("large", updatedLargeValue, "f2", "v2"));
        MapScanCursor<String, String> batch3 =
                buildMapCursor(KeyDetailQuery.INITIAL_CURSOR, true, Map.of("f3", "v3"));

        AtomicInteger hscanCalls = new AtomicInteger();
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(-1L)).when(reactiveCommands).pttl(HASH_KEY);
        Mockito.doReturn(Mono.just(3L)).when(reactiveCommands).hlen(HASH_KEY);
        Mockito.doReturn(Flux.just(6_100_000L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doAnswer(inv -> {
                    int call = hscanCalls.incrementAndGet();
                    if (call == 1) {
                        return Mono.just(batch1);
                    }
                    return Mono.just(call == 2 ? batch2 : batch3);
                })
                .when(reactiveCommands)
                .hscan(Mockito.eq(HASH_KEY), Mockito.any(ScanCursor.class), Mockito.any(ScanArgs.class));

        StepVerifier.create(client.getHashKey(TARGET, query))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.hasMore()).isFalse();
                    Assertions.assertThat(actual.value())
                            .hasSize(3)
                            .containsEntry("large", updatedLargeValue)
                            .containsEntry("f2", "v2")
                            .containsEntry("f3", "v3");
                })
                .verifyComplete();
        Assertions.assertThat(hscanCalls.get()).isEqualTo(3);
    }

    @Test
    void givenValidOrWrongTypeKey_whenUpsertAndDeleteField_thenExecutesHsetAndHdelOrFailsValidation() {
        LettuceReactiveRedisHashClient client = new LettuceReactiveRedisHashClient(connectionManager);
        HashFieldWriteCommand writeCommand = new HashFieldWriteCommand(HASH_KEY, "email", "a@b.com");
        HashFieldDeleteCommand deleteCommand = new HashFieldDeleteCommand(HASH_KEY, "email");

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("hash")).when(reactiveCommands).type(HASH_KEY);
        Mockito.doReturn(Mono.just(true)).when(reactiveCommands).hset(HASH_KEY, "email", "a@b.com");
        Mockito.doReturn(Mono.just(1L)).when(reactiveCommands).hdel(HASH_KEY, "email");

        CollectionMutationResult expectedResult = new CollectionMutationResult(HASH_KEY, 1L);

        StepVerifier.create(client.upsertField(TARGET, writeCommand))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();
        StepVerifier.create(client.deleteField(TARGET, deleteCommand))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();

        Mockito.doReturn(Mono.just("string")).when(reactiveCommands).type(HASH_KEY);
        StepVerifier.create(client.upsertField(TARGET, writeCommand))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("only 'hash' keys are supported"))
                .verify();

        Mockito.doReturn(Mono.just("none")).when(reactiveCommands).type(HASH_KEY);
        StepVerifier.create(client.deleteField(TARGET, deleteCommand))
                .expectError(KeyNotFoundException.class)
                .verify();
    }

    private static MapScanCursor<String, String> buildMapCursor(
            String cursor, boolean finished, Map<String, String> entries) {
        MapScanCursor<String, String> scanCursor = new MapScanCursor<>();
        scanCursor.setCursor(cursor);
        scanCursor.setFinished(finished);
        scanCursor.getMap().putAll(entries);
        return scanCursor;
    }
}
