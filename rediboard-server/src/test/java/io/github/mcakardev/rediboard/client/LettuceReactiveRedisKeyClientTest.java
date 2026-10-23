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
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.protocol.CommandArgs;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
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
    private static final String CURSOR_15 = "15";
    private static final String CURSOR_28 = "28";
    private static final long TOTAL_ESTIMATE = 42L;
    private static final long PTTL_3600_SEC_MS = 3_600_000L;
    private static final long PTTL_500_MS = 500L;
    private static final long NO_TTL = -1L;

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    @Test
    void givenSingleFinishedScanBatch_whenScanKeys_thenReturnsKeysWithConvertedTtlAndNoMorePages() {
        LettuceReactiveRedisKeyClient client = new LettuceReactiveRedisKeyClient(connectionManager);
        KeyScanQuery query = new KeyScanQuery(KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, 10);
        KeyScanCursor<String> cursorResult = buildCursor(KeyScanQuery.INITIAL_CURSOR, true, List.of(KEY_USER_1, KEY_USER_2));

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

    private static String renderArguments(KeyScanArgs scanArgs) {
        CommandArgs<String, String> commandArgs = new CommandArgs<>(StringCodec.UTF8);
        scanArgs.build(commandArgs);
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
