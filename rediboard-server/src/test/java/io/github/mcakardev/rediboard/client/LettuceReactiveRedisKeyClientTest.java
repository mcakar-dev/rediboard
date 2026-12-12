package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.exception.KeyAlreadyExistsException;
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
import io.lettuce.core.output.CommandOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.CommandType;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class LettuceReactiveRedisKeyClientTest {

    private static final int DEFAULT_PORT = 6379;
    private static final ConnectionTarget TARGET =
            new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);
    private static final String KEY_USER_1 = "user:1";
    private static final String KEY_USER_2 = "user:2";
    private static final String KEY_EXPIRED = "user:expired";
    private static final String EXACT_LOCK_KEY = "schedule_master_lock:jsure-digital-services";
    private static final String LOCK_EXCLUDE_PATTERN = "schedule_master_lock:*";
    private static final String LOCK_WILDCARD_PATTERN = "*schedule_master_lock*";
    private static final String TYPE_STRING = "string";
    private static final String TYPE_NONE = "none";
    private static final String SCAN_COUNT_KEYWORD = "COUNT";
    private static final String CURSOR_15 = "15";
    private static final String CURSOR_28 = "28";
    private static final int DEFAULT_PAGE_COUNT = 100;
    private static final int SMALL_PAGE_COUNT = 50;
    private static final int LARGE_BATCH_KEY_COUNT = 300;
    private static final long TOTAL_ESTIMATE = 42L;
    private static final long PTTL_3600_SEC_MS = 3_600_000L;
    private static final long PTTL_3600_SEC = 3_600L;
    private static final long PTTL_500_MS = 500L;
    private static final long NO_TTL = -1L;
    private static final long MISSING_KEY_PTTL = -2L;

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    @Test
    void givenSingleFinishedScanBatch_whenScanKeys_thenReturnsKeysWithConvertedTtlAndNoMorePages() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        KeyScanQuery query = new KeyScanQuery(
                KeyScanQuery.DEFAULT_PATTERN, "*:excluded", null, KeyScanQuery.INITIAL_CURSOR, 10);
        KeyScanCursor<String> cursorResult = buildCursor(
                KeyScanQuery.INITIAL_CURSOR, true, List.of(KEY_USER_1, KEY_USER_2, "user:excluded"));

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();
        Mockito.doReturn(Mono.just(cursorResult))
                .when(reactiveCommands)
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));
        Mockito.doReturn(Mono.just("string")).when(reactiveCommands).type(KEY_USER_1);
        Mockito.doReturn(Mono.just(PTTL_3600_SEC_MS)).when(reactiveCommands).pttl(KEY_USER_1);
        Mockito.doReturn(Mono.just("hash")).when(reactiveCommands).type(KEY_USER_2);
        Mockito.doReturn(Mono.just(NO_TTL)).when(reactiveCommands).pttl(KEY_USER_2);

        KeyScanPage expected = new KeyScanPage(
                KeyScanQuery.INITIAL_CURSOR,
                false,
                TOTAL_ESTIMATE,
                List.of(
                        new RedisKeySummary(KEY_USER_1, "string", 3600L),
                        new RedisKeySummary(KEY_USER_2, "hash", NO_TTL)));

        StepVerifier.create(client.scanKeys(TARGET, query))
                .assertNext(page -> Assertions.assertThat(page).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();

        ArgumentCaptor<ConnectionTarget> targetCaptor = ArgumentCaptor.forClass(ConnectionTarget.class);
        Mockito.verify(connectionManager).getConnection(targetCaptor.capture());
        Assertions.assertThat(targetCaptor.getValue()).usingRecursiveComparison().isEqualTo(TARGET);
    }

    @Test
    void givenMultipleBatchesReachingTargetCountWithDuplicates_whenScanKeys_thenDeduplicatesAndStopsAtCount() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        KeyScanQuery query = new KeyScanQuery("user:*", RedisDataType.STRING, KeyScanQuery.INITIAL_CURSOR, 1);
        KeyScanCursor<String> firstBatch = buildCursor(CURSOR_15, false, List.of(KEY_USER_2, KEY_EXPIRED));
        KeyScanCursor<String> secondBatch = buildCursor(CURSOR_28, false, List.of(KEY_USER_2, KEY_USER_1));

        AtomicInteger scanInvocations = new AtomicInteger();
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.empty()).when(reactiveCommands).dbsize();
        Mockito.doAnswer(invocation -> Mono.just(scanInvocations.incrementAndGet() == 1 ? firstBatch : secondBatch))
                .when(reactiveCommands)
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));
        Mockito.doReturn(Mono.just("string")).when(reactiveCommands).type(KEY_USER_1);
        Mockito.doReturn(Mono.just(PTTL_500_MS)).when(reactiveCommands).pttl(KEY_USER_1);
        Mockito.doReturn(Mono.just("hash")).when(reactiveCommands).type(KEY_USER_2);
        Mockito.doReturn(Mono.just(NO_TTL)).when(reactiveCommands).pttl(KEY_USER_2);
        Mockito.doReturn(Mono.just("none")).when(reactiveCommands).type(KEY_EXPIRED);
        Mockito.doReturn(Mono.just(-2L)).when(reactiveCommands).pttl(KEY_EXPIRED);

        KeyScanPage expected = new KeyScanPage(
                CURSOR_28,
                true,
                0L,
                List.of(new RedisKeySummary(KEY_USER_1, "string", 1L)));

        StepVerifier.create(client.scanKeys(TARGET, query))
                .assertNext(page -> Assertions.assertThat(page).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();

        Assertions.assertThat(scanInvocations.get()).isEqualTo(2);
    }

    @Test
    void givenSparseKeyspaceWithEmptyBatches_whenScanKeys_thenStopsAtMaxScanIterations() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        KeyScanQuery query = new KeyScanQuery("missing:*", null, KeyScanQuery.INITIAL_CURSOR, 50);
        KeyScanCursor<String> emptyNonTerminalBatch = buildCursor(CURSOR_15, false, List.of());

        AtomicInteger scanInvocations = new AtomicInteger();
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();
        Mockito.doAnswer(invocation -> {
                    scanInvocations.incrementAndGet();
                    return Mono.just(emptyNonTerminalBatch);
                })
                .when(reactiveCommands)
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));

        KeyScanPage expected = new KeyScanPage(CURSOR_15, true, TOTAL_ESTIMATE, List.of());

        StepVerifier.create(client.scanKeys(TARGET, query))
                .assertNext(page -> Assertions.assertThat(page).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();

        Assertions.assertThat(scanInvocations.get()).isEqualTo(LettuceReactiveRedisKeyClient.MAX_SCAN_ITERATIONS);
    }

    @Test
    void givenUnfinishedFlagWithZeroCursorString_whenScanKeys_thenTreatsZeroCursorAsFinished() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        KeyScanQuery query = new KeyScanQuery(KeyScanQuery.DEFAULT_PATTERN, null, CURSOR_15, 10);
        KeyScanCursor<String> zeroCursorBatch = buildCursor(KeyScanQuery.INITIAL_CURSOR, false, List.of());

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(0L)).when(reactiveCommands).dbsize();
        Mockito.doReturn(Mono.just(zeroCursorBatch))
                .when(reactiveCommands)
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));

        KeyScanPage expected = new KeyScanPage(KeyScanQuery.INITIAL_CURSOR, false, 0L, List.of());

        StepVerifier.create(client.scanKeys(TARGET, query))
                .assertNext(page -> Assertions.assertThat(page).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();
    }

    @Test
    void givenVariousPttlMillis_whenConvertPttlToSeconds_thenReturnsExpectedSeconds() {
        Assertions.assertThat(LettuceReactiveRedisKeyClient.convertPttlToSeconds(-2L)).isEqualTo(-2L);
        Assertions.assertThat(LettuceReactiveRedisKeyClient.convertPttlToSeconds(-1L)).isEqualTo(-1L);
        Assertions.assertThat(LettuceReactiveRedisKeyClient.convertPttlToSeconds(0L)).isZero();
        Assertions.assertThat(LettuceReactiveRedisKeyClient.convertPttlToSeconds(1L)).isEqualTo(1L);
        Assertions.assertThat(LettuceReactiveRedisKeyClient.convertPttlToSeconds(1000L)).isEqualTo(1L);
        Assertions.assertThat(LettuceReactiveRedisKeyClient.convertPttlToSeconds(1001L)).isEqualTo(2L);
    }

    @Test
    void givenPttlNearLongMaxValue_whenConvertPttlToSeconds_thenCeilsWithoutOverflow() {
        long expected = Long.MAX_VALUE / 1_000L + 1L;

        Assertions.assertThat(LettuceReactiveRedisKeyClient.convertPttlToSeconds(Long.MAX_VALUE))
                .isEqualTo(expected);
        Assertions.assertThat(LettuceReactiveRedisKeyClient.convertPttlToSeconds(Long.MAX_VALUE - 1L))
                .isPositive();
    }

    @Test
    void givenTypeFilterAndNoTypeFilter_whenScanKeys_thenPassesTypeArgumentOnlyWhenPresent() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        KeyScanCursor<String> finished = buildCursor(KeyScanQuery.INITIAL_CURSOR, true, List.of());

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();
        Mockito.doReturn(Mono.just(finished))
                .when(reactiveCommands)
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));

        StepVerifier.create(client.scanKeys(
                        TARGET,
                        new KeyScanQuery("*", RedisDataType.HASH, KeyScanQuery.INITIAL_CURSOR, 10)))
                .expectNextCount(1)
                .verifyComplete();
        StepVerifier.create(client.scanKeys(
                        TARGET, new KeyScanQuery("*", null, KeyScanQuery.INITIAL_CURSOR, 10)))
                .expectNextCount(1)
                .verifyComplete();

        ArgumentCaptor<KeyScanArgs> argsCaptor = ArgumentCaptor.forClass(KeyScanArgs.class);
        Mockito.verify(reactiveCommands, Mockito.times(2))
                .scan(Mockito.any(ScanCursor.class), argsCaptor.capture());
        Assertions.assertThat(renderArguments(argsCaptor.getAllValues().get(0))).contains("TYPE", "hash");
        Assertions.assertThat(renderArguments(argsCaptor.getAllValues().get(1))).doesNotContain("TYPE");
    }

    @Test
    void givenExactKeyPattern_whenScanKeys_thenLooksUpKeyDirectlyWithoutScanning() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        KeyScanQuery query =
                new KeyScanQuery(EXACT_LOCK_KEY, null, KeyScanQuery.INITIAL_CURSOR, DEFAULT_PAGE_COUNT);

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();
        Mockito.doReturn(Mono.just(TYPE_STRING)).when(reactiveCommands).type(EXACT_LOCK_KEY);
        Mockito.doReturn(Mono.just(PTTL_3600_SEC_MS)).when(reactiveCommands).pttl(EXACT_LOCK_KEY);

        KeyScanPage expected = new KeyScanPage(
                KeyScanQuery.INITIAL_CURSOR,
                false,
                TOTAL_ESTIMATE,
                List.of(new RedisKeySummary(EXACT_LOCK_KEY, TYPE_STRING, PTTL_3600_SEC)));

        StepVerifier.create(client.scanKeys(TARGET, query))
                .assertNext(page -> Assertions.assertThat(page).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();

        Mockito.verify(reactiveCommands, Mockito.never())
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));
    }

    @Test
    void givenMissingExactKeyPattern_whenScanKeys_thenReturnsEmptyPageWithoutScanning() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();
        Mockito.doReturn(Mono.just(TYPE_NONE)).when(reactiveCommands).type(EXACT_LOCK_KEY);
        Mockito.doReturn(Mono.just(MISSING_KEY_PTTL)).when(reactiveCommands).pttl(EXACT_LOCK_KEY);

        KeyScanPage emptyExpected =
                new KeyScanPage(KeyScanQuery.INITIAL_CURSOR, false, TOTAL_ESTIMATE, List.of());

        StepVerifier.create(client.scanKeys(
                        TARGET,
                        new KeyScanQuery(EXACT_LOCK_KEY, null, KeyScanQuery.INITIAL_CURSOR, DEFAULT_PAGE_COUNT)))
                .assertNext(page -> Assertions.assertThat(page).usingRecursiveComparison().isEqualTo(emptyExpected))
                .verifyComplete();

        Mockito.verify(reactiveCommands, Mockito.never())
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));
    }

    @Test
    void givenExcludedExactKeyPattern_whenScanKeys_thenReturnsEmptyPageWithoutQueryingKeyOrScanning() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();

        KeyScanPage emptyExpected =
                new KeyScanPage(KeyScanQuery.INITIAL_CURSOR, false, TOTAL_ESTIMATE, List.of());

        StepVerifier.create(client.scanKeys(
                        TARGET,
                        new KeyScanQuery(
                                EXACT_LOCK_KEY,
                                LOCK_EXCLUDE_PATTERN,
                                null,
                                KeyScanQuery.INITIAL_CURSOR,
                                DEFAULT_PAGE_COUNT)))
                .assertNext(page -> Assertions.assertThat(page).usingRecursiveComparison().isEqualTo(emptyExpected))
                .verifyComplete();

        Mockito.verify(reactiveCommands, Mockito.never()).type(Mockito.anyString());
        Mockito.verify(reactiveCommands, Mockito.never()).pttl(Mockito.anyString());
        Mockito.verify(reactiveCommands, Mockito.never())
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));
    }

    @Test
    void givenExactKeyPatternWithTypeMismatch_whenScanKeys_thenReturnsEmptyWithoutScanning() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();
        Mockito.doReturn(Mono.just(TYPE_STRING)).when(reactiveCommands).type(EXACT_LOCK_KEY);
        Mockito.doReturn(Mono.just(PTTL_3600_SEC_MS)).when(reactiveCommands).pttl(EXACT_LOCK_KEY);

        KeyScanPage emptyExpected =
                new KeyScanPage(KeyScanQuery.INITIAL_CURSOR, false, TOTAL_ESTIMATE, List.of());

        StepVerifier.create(client.scanKeys(
                        TARGET,
                        new KeyScanQuery(
                                EXACT_LOCK_KEY,
                                RedisDataType.HASH,
                                KeyScanQuery.INITIAL_CURSOR,
                                DEFAULT_PAGE_COUNT)))
                .assertNext(page -> Assertions.assertThat(page).usingRecursiveComparison().isEqualTo(emptyExpected))
                .verifyComplete();

        Mockito.verify(reactiveCommands, Mockito.never())
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));
    }

    @Test
    void givenExactKeyPatternWithNonInitialCursor_whenScanKeys_thenFallsBackToScan() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        KeyScanCursor<String> finished = buildCursor(KeyScanQuery.INITIAL_CURSOR, true, List.of());

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();
        Mockito.doReturn(Mono.just(finished))
                .when(reactiveCommands)
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));

        KeyScanPage emptyExpected =
                new KeyScanPage(KeyScanQuery.INITIAL_CURSOR, false, TOTAL_ESTIMATE, List.of());

        StepVerifier.create(client.scanKeys(
                        TARGET,
                        new KeyScanQuery(EXACT_LOCK_KEY, null, CURSOR_15, DEFAULT_PAGE_COUNT)))
                .assertNext(page -> Assertions.assertThat(page).usingRecursiveComparison().isEqualTo(emptyExpected))
                .verifyComplete();

        Mockito.verify(reactiveCommands).scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));
        Mockito.verify(reactiveCommands, Mockito.never()).type(Mockito.anyString());
    }

    @Test
    void givenFilteredWildcardPatternAcrossMultipleIterations_whenScanKeys_thenUsesRequestedCountFirstAndExpandsOnRetry() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        KeyScanCursor<String> firstBatch = buildCursor(CURSOR_15, false, List.of());
        KeyScanCursor<String> secondBatch = buildCursor(KeyScanQuery.INITIAL_CURSOR, true, List.of());

        AtomicInteger scanInvocations = new AtomicInteger();
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();
        Mockito.doAnswer(invocation -> Mono.just(scanInvocations.incrementAndGet() == 1 ? firstBatch : secondBatch))
                .when(reactiveCommands)
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));

        StepVerifier.create(client.scanKeys(
                        TARGET,
                        new KeyScanQuery(LOCK_WILDCARD_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, SMALL_PAGE_COUNT)))
                .expectNextCount(1)
                .verifyComplete();

        ArgumentCaptor<KeyScanArgs> argsCaptor = ArgumentCaptor.forClass(KeyScanArgs.class);
        Mockito.verify(reactiveCommands, Mockito.times(2))
                .scan(Mockito.any(ScanCursor.class), argsCaptor.capture());
        Assertions.assertThat(renderArguments(argsCaptor.getAllValues().get(0)))
                .contains(SCAN_COUNT_KEYWORD, String.valueOf(SMALL_PAGE_COUNT));
        Assertions.assertThat(renderArguments(argsCaptor.getAllValues().get(1)))
                .contains(SCAN_COUNT_KEYWORD, String.valueOf(LettuceReactiveRedisKeyClient.FILTERED_SCAN_BATCH_SIZE));
    }

    @Test
    void givenLargeScanBatch_whenScanKeys_thenBoundsMetadataConcurrencyBelowQueueLimit() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        List<String> largeBatchKeys = IntStream.range(0, LARGE_BATCH_KEY_COUNT)
                .mapToObj(index -> KEY_USER_1 + ":" + index)
                .toList();
        KeyScanCursor<String> finished = buildCursor(KeyScanQuery.INITIAL_CURSOR, true, largeBatchKeys);

        AtomicInteger activeCalls = new AtomicInteger();
        AtomicInteger maxObservedConcurrency = new AtomicInteger();
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();
        Mockito.doReturn(Mono.just(finished))
                .when(reactiveCommands)
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));
        Mockito.doAnswer(invocation -> Mono.defer(() -> {
                    int concurrent = activeCalls.incrementAndGet();
                    maxObservedConcurrency.accumulateAndGet(concurrent, Math::max);
                    return Mono.just(TYPE_STRING).doFinally(signal -> activeCalls.decrementAndGet());
                }))
                .when(reactiveCommands)
                .type(Mockito.anyString());
        Mockito.doReturn(Mono.just(NO_TTL)).when(reactiveCommands).pttl(Mockito.anyString());

        StepVerifier.create(client.scanKeys(
                        TARGET,
                        new KeyScanQuery(KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, LARGE_BATCH_KEY_COUNT)))
                .assertNext(page -> Assertions.assertThat(page.keys()).hasSize(LARGE_BATCH_KEY_COUNT))
                .verifyComplete();

        Assertions.assertThat(maxObservedConcurrency.get())
                .isLessThanOrEqualTo(LettuceReactiveRedisKeyClient.METADATA_CONCURRENCY);
    }

    @Test
    void givenTypeFilteredScanReachingMetadataBudget_whenScanKeys_thenStopsBeforeQueueSaturation() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        List<String> halfBudgetKeys1 = IntStream.range(0, 600)
                .mapToObj(index -> "batch1:" + index)
                .toList();
        List<String> halfBudgetKeys2 = IntStream.range(0, 500)
                .mapToObj(index -> "batch2:" + index)
                .toList();
        KeyScanCursor<String> batch1 = buildCursor(CURSOR_15, false, halfBudgetKeys1);
        KeyScanCursor<String> batch2 = buildCursor(CURSOR_28, false, halfBudgetKeys2);

        AtomicInteger scanCalls = new AtomicInteger();
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(TOTAL_ESTIMATE)).when(reactiveCommands).dbsize();
        Mockito.doAnswer(inv -> Mono.just(scanCalls.incrementAndGet() == 1 ? batch1 : batch2))
                .when(reactiveCommands)
                .scan(Mockito.any(ScanCursor.class), Mockito.any(KeyScanArgs.class));
        Mockito.doReturn(Mono.just("hash")).when(reactiveCommands).type(Mockito.anyString());
        Mockito.doReturn(Mono.just(NO_TTL)).when(reactiveCommands).pttl(Mockito.anyString());

        StepVerifier.create(client.scanKeys(
                        TARGET,
                        new KeyScanQuery("*", RedisDataType.STRING, KeyScanQuery.INITIAL_CURSOR, 50)))
                .assertNext(page -> {
                    Assertions.assertThat(page.hasMore()).isTrue();
                    Assertions.assertThat(page.cursor()).isEqualTo(CURSOR_28);
                    Assertions.assertThat(page.keys()).isEmpty();
                })
                .verifyComplete();

        Assertions.assertThat(scanCalls.get()).isEqualTo(2);
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenExistingSmallStringKey_whenGetStringKey_thenReturnsFullDetailWithMemoryUsage() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(PTTL_3600_SEC_MS)).when(reactiveCommands).pttl(KEY_USER_1);
        Mockito.doReturn(Mono.just(12L)).when(reactiveCommands).strlen(KEY_USER_1);
        Mockito.doReturn(Flux.just(64L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doReturn(Mono.just("hello-world!")).when(reactiveCommands).get(KEY_USER_1);

        RedisStringKeyDetail expected = new RedisStringKeyDetail(
                KEY_USER_1, "string", 3600L, 12L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "hello-world!");

        StepVerifier.create(client.getStringKey(TARGET, KEY_USER_1, false))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();

        ArgumentCaptor<CommandArgs<String, String>> argsCaptor = ArgumentCaptor.forClass(CommandArgs.class);
        Mockito.verify(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), argsCaptor.capture());
        Assertions.assertThat(argsCaptor.getValue().toCommandString()).contains("USAGE", KEY_USER_1, "SAMPLES", "5");
        Mockito.verify(reactiveCommands, Mockito.never()).type(Mockito.anyString());
    }

    @Test
    void givenLargeStringKeyAndForceFalse_whenGetStringKey_thenOmitsValueAndSetsTruncatedFlag() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        long overOneMb = LettuceReactiveRedisKeyClient.MAX_INLINE_STRING_BYTES + 1L;
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(NO_TTL)).when(reactiveCommands).pttl(KEY_USER_1);
        Mockito.doReturn(Mono.just(overOneMb)).when(reactiveCommands).strlen(KEY_USER_1);
        Mockito.doReturn(Flux.error(new RedisException("ERR MEMORY USAGE unsupported")))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));

        RedisStringKeyDetail expected = new RedisStringKeyDetail(
                KEY_USER_1, "string", NO_TTL, overOneMb, 0L, RedisStringKeyDetail.UTF8_ENCODING, true, null);

        StepVerifier.create(client.getStringKey(TARGET, KEY_USER_1, false))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();

        Mockito.verify(reactiveCommands, Mockito.never()).get(Mockito.anyString());
    }

    @Test
    void givenLargeStringKeyAndForceTrue_whenGetStringKey_thenFetchesFullValue() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        long overOneMb = LettuceReactiveRedisKeyClient.MAX_INLINE_STRING_BYTES + 10L;
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(NO_TTL)).when(reactiveCommands).pttl(KEY_USER_1);
        Mockito.doReturn(Mono.just(overOneMb)).when(reactiveCommands).strlen(KEY_USER_1);
        Mockito.doReturn(Flux.empty())
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doReturn(Mono.just("full-payload")).when(reactiveCommands).get(KEY_USER_1);

        RedisStringKeyDetail expected = new RedisStringKeyDetail(
                KEY_USER_1, "string", NO_TTL, overOneMb, 0L, RedisStringKeyDetail.UTF8_ENCODING, false, "full-payload");

        StepVerifier.create(client.getStringKey(TARGET, KEY_USER_1, true))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected))
                .verifyComplete();
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenStringKeyExceedingMaxForcedBytes_whenGetStringKeyWithForceTrue_thenEmitsIllegalArgumentException() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        long overMaxForced = LettuceReactiveRedisKeyClient.MAX_FORCED_STRING_BYTES + 1L;
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(NO_TTL)).when(reactiveCommands).pttl(KEY_USER_1);
        Mockito.doReturn(Mono.just(overMaxForced)).when(reactiveCommands).strlen(KEY_USER_1);
        Mockito.doReturn(Flux.empty())
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));

        StepVerifier.create(client.getStringKey(TARGET, KEY_USER_1, true))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("exceeds maximum loadable limit"))
                .verify();

        Mockito.verify(reactiveCommands, Mockito.never()).get(Mockito.anyString());
    }

    @Test
    void givenMissingOrExistingKey_whenResolveKeyType_thenEmitsKeyNotFoundExceptionOrResolvedType() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("none")).when(reactiveCommands).type(KEY_EXPIRED);

        StepVerifier.create(client.resolveKeyType(TARGET, KEY_EXPIRED))
                .expectError(KeyNotFoundException.class)
                .verify();

        Mockito.doReturn(Mono.just("hash")).when(reactiveCommands).type(KEY_USER_2);
        StepVerifier.create(client.resolveKeyType(TARGET, KEY_USER_2))
                .expectNext(RedisDataType.HASH)
                .verifyComplete();
    }

    @Test
    void givenCommandWithPositiveTtl_whenSetStringKey_thenUsesSetArgsExAndReturnsDetail() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        StringKeyWriteCommand command = new StringKeyWriteCommand(KEY_USER_1, "val", 60L);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("OK"))
                .when(reactiveCommands)
                .set(Mockito.eq(KEY_USER_1), Mockito.eq("val"), Mockito.any(SetArgs.class));
        Mockito.doReturn(Mono.just(60_000L)).when(reactiveCommands).pttl(KEY_USER_1);
        Mockito.doReturn(Mono.just(3L)).when(reactiveCommands).strlen(KEY_USER_1);
        Mockito.doReturn(Flux.just(48L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doReturn(Mono.just("val")).when(reactiveCommands).get(KEY_USER_1);

        StepVerifier.create(client.setStringKey(TARGET, command))
                .assertNext(detail -> {
                    Assertions.assertThat(detail.key()).isEqualTo(KEY_USER_1);
                    Assertions.assertThat(detail.ttl()).isEqualTo(60L);
                    Assertions.assertThat(detail.value()).isEqualTo("val");
                })
                .verifyComplete();
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenCommandWithoutPositiveTtl_whenSetStringKey_thenUsesSetArgsNxWithoutEx() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        StringKeyWriteCommand nullTtlCommand = new StringKeyWriteCommand(KEY_USER_1, "val", null);
        StringKeyWriteCommand persistentTtlCommand =
                new StringKeyWriteCommand(KEY_USER_1, "val", StringKeyWriteCommand.PERSISTENT_TTL);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("OK"))
                .when(reactiveCommands)
                .set(Mockito.eq(KEY_USER_1), Mockito.eq("val"), Mockito.any(SetArgs.class));
        Mockito.doReturn(Mono.just(NO_TTL)).when(reactiveCommands).pttl(KEY_USER_1);
        Mockito.doReturn(Mono.just(3L)).when(reactiveCommands).strlen(KEY_USER_1);
        Mockito.doReturn(Flux.just(48L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doReturn(Mono.just("val")).when(reactiveCommands).get(KEY_USER_1);

        StepVerifier.create(client.setStringKey(TARGET, nullTtlCommand))
                .expectNextCount(1)
                .verifyComplete();
        StepVerifier.create(client.setStringKey(TARGET, persistentTtlCommand))
                .expectNextCount(1)
                .verifyComplete();

        ArgumentCaptor<SetArgs> setArgsCaptor = ArgumentCaptor.forClass(SetArgs.class);
        Mockito.verify(reactiveCommands, Mockito.times(2))
                .set(Mockito.eq(KEY_USER_1), Mockito.eq("val"), setArgsCaptor.capture());
        Assertions.assertThat(renderSetArgs(setArgsCaptor.getAllValues().get(0)))
                .contains("NX")
                .doesNotContain("EX");
        Assertions.assertThat(renderSetArgs(setArgsCaptor.getAllValues().get(1)))
                .contains("NX")
                .doesNotContain("EX");
    }

    @Test
    void givenExistingKey_whenSetStringKey_thenEmitsKeyAlreadyExistsException() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        StringKeyWriteCommand command = new StringKeyWriteCommand(KEY_USER_1, "val", 60L);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.empty())
                .when(reactiveCommands)
                .set(Mockito.eq(KEY_USER_1), Mockito.eq("val"), Mockito.any(SetArgs.class));

        StepVerifier.create(client.setStringKey(TARGET, command))
                .expectError(KeyAlreadyExistsException.class)
                .verify();

        ArgumentCaptor<SetArgs> setArgsCaptor = ArgumentCaptor.forClass(SetArgs.class);
        Mockito.verify(reactiveCommands).set(Mockito.eq(KEY_USER_1), Mockito.eq("val"), setArgsCaptor.capture());
        Assertions.assertThat(renderSetArgs(setArgsCaptor.getValue())).contains("NX", "EX", "60");
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenExistingStringMissingOrNonStringKey_whenUpdateStringKey_thenValidatesTypeAndTtlSemantics() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        StringKeyWriteCommand validUpdate = new StringKeyWriteCommand(KEY_USER_1, "updated", 60L);
        StringKeyWriteCommand keepTtlUpdate = new StringKeyWriteCommand(KEY_USER_1, "updated", null);
        StringKeyWriteCommand persistUpdate =
                new StringKeyWriteCommand(KEY_USER_1, "updated", StringKeyWriteCommand.PERSISTENT_TTL);
        StringKeyWriteCommand missingUpdate = new StringKeyWriteCommand(KEY_EXPIRED, "updated", null);
        StringKeyWriteCommand hashUpdate = new StringKeyWriteCommand(KEY_USER_2, "updated", null);

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("string")).when(reactiveCommands).type(KEY_USER_1);
        Mockito.doReturn(Mono.just("none")).when(reactiveCommands).type(KEY_EXPIRED);
        Mockito.doReturn(Mono.just("hash")).when(reactiveCommands).type(KEY_USER_2);
        Mockito.doReturn(Mono.just("OK"))
                .when(reactiveCommands)
                .set(Mockito.eq(KEY_USER_1), Mockito.eq("updated"), Mockito.any(SetArgs.class));
        Mockito.doReturn(Mono.just("OK"))
                .when(reactiveCommands)
                .set(KEY_USER_1, "updated");
        Mockito.doReturn(Mono.just(60_000L)).when(reactiveCommands).pttl(KEY_USER_1);
        Mockito.doReturn(Mono.just(7L)).when(reactiveCommands).strlen(KEY_USER_1);
        Mockito.doReturn(Flux.just(48L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doReturn(Mono.just("updated")).when(reactiveCommands).get(KEY_USER_1);

        StepVerifier.create(client.updateStringKey(TARGET, validUpdate))
                .assertNext(detail -> Assertions.assertThat(detail.value()).isEqualTo("updated"))
                .verifyComplete();
        StepVerifier.create(client.updateStringKey(TARGET, keepTtlUpdate))
                .assertNext(detail -> Assertions.assertThat(detail.value()).isEqualTo("updated"))
                .verifyComplete();
        StepVerifier.create(client.updateStringKey(TARGET, persistUpdate))
                .assertNext(detail -> Assertions.assertThat(detail.value()).isEqualTo("updated"))
                .verifyComplete();
        StepVerifier.create(client.updateStringKey(TARGET, missingUpdate))
                .expectError(KeyNotFoundException.class)
                .verify();
        StepVerifier.create(client.updateStringKey(TARGET, hashUpdate))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("only 'string' keys are supported"))
                .verify();

        ArgumentCaptor<SetArgs> setArgsCaptor = ArgumentCaptor.forClass(SetArgs.class);
        Mockito.verify(reactiveCommands, Mockito.times(2))
                .set(Mockito.eq(KEY_USER_1), Mockito.eq("updated"), setArgsCaptor.capture());
        Assertions.assertThat(renderSetArgs(setArgsCaptor.getAllValues().get(0))).contains("EX", "60");
        Assertions.assertThat(renderSetArgs(setArgsCaptor.getAllValues().get(1))).contains("KEEPTTL");
        Mockito.verify(reactiveCommands).set(KEY_USER_1, "updated");
        Mockito.verify(reactiveCommands, Mockito.never()).set(Mockito.eq(KEY_EXPIRED), Mockito.anyString());
        Mockito.verify(reactiveCommands, Mockito.never()).set(Mockito.eq(KEY_USER_2), Mockito.anyString());
    }

    @Test
    void givenExistingAndMissingKey_whenDeleteKey_thenReturnsBooleanFromUnlinkCount() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(1L)).when(reactiveCommands).unlink(KEY_USER_1);
        Mockito.doReturn(Mono.just(0L)).when(reactiveCommands).unlink(KEY_EXPIRED);

        StepVerifier.create(client.deleteKey(TARGET, KEY_USER_1))
                .expectNext(true)
                .verifyComplete();
        StepVerifier.create(client.deleteKey(TARGET, KEY_EXPIRED))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void givenDeleteSetTtlAndRemoveTtlBulkCommands_whenExecuteBulkOperation_thenRunsExpectedRedisCommands() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(2L)).when(reactiveCommands).unlink(KEY_USER_1, KEY_USER_2);
        Mockito.doReturn(Mono.just(true)).when(reactiveCommands).expire(KEY_USER_1, 120L);
        Mockito.doReturn(Mono.just(false)).when(reactiveCommands).expire(KEY_USER_2, 120L);
        Mockito.doReturn(Mono.just(true)).when(reactiveCommands).persist(KEY_USER_1);
        Mockito.doReturn(Mono.just(false)).when(reactiveCommands).persist(KEY_USER_2);

        BulkKeyOperationCommand deleteCmd =
                new BulkKeyOperationCommand(BulkOperationType.DELETE, List.of(KEY_USER_1, KEY_USER_2), null);
        BulkKeyOperationCommand setTtlCmd =
                new BulkKeyOperationCommand(BulkOperationType.SET_TTL, List.of(KEY_USER_1, KEY_USER_2), 120L);
        BulkKeyOperationCommand removeTtlCmd =
                new BulkKeyOperationCommand(BulkOperationType.REMOVE_TTL, List.of(KEY_USER_1, KEY_USER_2), null);

        StepVerifier.create(client.executeBulkOperation(TARGET, deleteCmd))
                .expectNext(new BulkKeyOperationResult(BulkOperationType.DELETE, 2, 2L))
                .verifyComplete();
        StepVerifier.create(client.executeBulkOperation(TARGET, setTtlCmd))
                .expectNext(new BulkKeyOperationResult(BulkOperationType.SET_TTL, 2, 1L))
                .verifyComplete();
        StepVerifier.create(client.executeBulkOperation(TARGET, removeTtlCmd))
                .expectNext(new BulkKeyOperationResult(BulkOperationType.REMOVE_TTL, 2, 1L))
                .verifyComplete();
    }

    private static String renderArguments(KeyScanArgs scanArgs) {
        CommandArgs<String, String> commandArgs = new CommandArgs<>(StringCodec.UTF8);
        scanArgs.build(commandArgs);
        return commandArgs.toCommandString();
    }

    private static String renderSetArgs(SetArgs setArgs) {
        CommandArgs<String, String> commandArgs = new CommandArgs<>(StringCodec.UTF8);
        setArgs.build(commandArgs);
        return commandArgs.toCommandString();
    }

    private static KeyScanCursor<String> buildCursor(String cursor, boolean finished, List<String> keys) {
        KeyScanCursor<String> scanCursor = new KeyScanCursor<>();
        scanCursor.setCursor(cursor);
        scanCursor.setFinished(finished);
        scanCursor.getKeys().addAll(keys);
        return scanCursor;
    }
}
