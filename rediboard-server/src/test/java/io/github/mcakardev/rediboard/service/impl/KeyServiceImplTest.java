package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisHashClient;
import io.github.mcakardev.rediboard.client.ReactiveRedisKeyClient;
import io.github.mcakardev.rediboard.client.ReactiveRedisListClient;
import io.github.mcakardev.rediboard.client.ReactiveRedisSetClient;
import io.github.mcakardev.rediboard.client.ReactiveRedisStreamClient;
import io.github.mcakardev.rediboard.client.ReactiveRedisZSetClient;
import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.exception.ReadOnlyInstanceException;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationCommand;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisHashKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.domain.RedisListKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisStreamKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisZSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.ScoredMember;
import io.github.mcakardev.rediboard.model.domain.StreamEntry;
import io.github.mcakardev.rediboard.model.domain.StringKeyWriteCommand;
import io.github.mcakardev.rediboard.model.enums.BulkOperationType;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.strategy.HashKeyDetailReaderStrategy;
import io.github.mcakardev.rediboard.service.strategy.ListKeyDetailReaderStrategy;
import io.github.mcakardev.rediboard.service.strategy.SetKeyDetailReaderStrategy;
import io.github.mcakardev.rediboard.service.strategy.StreamKeyDetailReaderStrategy;
import io.github.mcakardev.rediboard.service.strategy.StringKeyDetailReaderStrategy;
import io.github.mcakardev.rediboard.service.strategy.ZSetKeyDetailReaderStrategy;
import io.lettuce.core.RedisCommandTimeoutException;
import io.lettuce.core.RedisConnectionException;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class KeyServiceImplTest {

    private static final String INSTANCE_ID = "localhost-6379-0";
    private static final int DATABASE_INDEX = 2;
    private static final int DEFAULT_PORT = 6379;
    private static final String SAMPLE_KEY = "session:1";
    private static final String SAMPLE_TYPE = "string";
    private static final long SAMPLE_TTL = 120L;
    private static final long TOTAL_ESTIMATE = 10L;

    @Mock
    private InstanceService instanceService;

    @Mock
    private ReactiveRedisKeyClient keyClient;

    @Mock
    private ReactiveRedisHashClient hashClient;

    @Mock
    private ReactiveRedisSetClient setClient;

    @Mock
    private ReactiveRedisListClient listClient;

    @Mock
    private ReactiveRedisZSetClient zSetClient;

    @Mock
    private ReactiveRedisStreamClient streamClient;

    private KeyServiceImpl keyService;

    @BeforeEach
    void setUp() {
        keyService = new KeyServiceImpl(
                instanceService,
                keyClient,
                List.of(
                        new StringKeyDetailReaderStrategy(keyClient),
                        new HashKeyDetailReaderStrategy(hashClient),
                        new SetKeyDetailReaderStrategy(setClient),
                        new ListKeyDetailReaderStrategy(listClient),
                        new ZSetKeyDetailReaderStrategy(zSetClient),
                        new StreamKeyDetailReaderStrategy(streamClient)));
    }

    @Test
    void givenValidInstanceDatabaseAndQuery_whenScanKeys_thenResolvesTargetAndReturnsPage() {
        ConnectionTarget resolvedTarget = new ConnectionTarget(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        ConnectionTarget expectedTarget = new ConnectionTarget(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        KeyScanQuery query = new KeyScanQuery("session:*", null, KeyScanQuery.INITIAL_CURSOR, 50);
        KeyScanQuery expectedQuery = new KeyScanQuery("session:*", null, KeyScanQuery.INITIAL_CURSOR, 50);
        KeyScanPage mockPage = new KeyScanPage(
                KeyScanQuery.INITIAL_CURSOR,
                false,
                TOTAL_ESTIMATE,
                List.of(new RedisKeySummary(SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL)));
        KeyScanPage expectedPage = new KeyScanPage(
                KeyScanQuery.INITIAL_CURSOR,
                false,
                TOTAL_ESTIMATE,
                List.of(new RedisKeySummary(SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL)));

        Mockito.doReturn(resolvedTarget).when(instanceService).resolveTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(mockPage))
                .when(keyClient)
                .scanKeys(Mockito.any(ConnectionTarget.class), Mockito.any(KeyScanQuery.class));

        StepVerifier.create(keyService.scanKeys(INSTANCE_ID, DATABASE_INDEX, query))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedPage))
                .verifyComplete();

        ArgumentCaptor<ConnectionTarget> targetCaptor = ArgumentCaptor.forClass(ConnectionTarget.class);
        ArgumentCaptor<KeyScanQuery> queryCaptor = ArgumentCaptor.forClass(KeyScanQuery.class);
        Mockito.verify(keyClient).scanKeys(targetCaptor.capture(), queryCaptor.capture());
        Assertions.assertThat(targetCaptor.getValue()).usingRecursiveComparison().isEqualTo(expectedTarget);
        Assertions.assertThat(queryCaptor.getValue()).usingRecursiveComparison().isEqualTo(expectedQuery);
    }

    @Test
    void givenNullQuery_whenScanKeysOrGetKeyDetail_thenThrowsNullPointerException() {
        Assertions.assertThatThrownBy(() -> keyService.scanKeys(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("query must not be null");
        Assertions.assertThatThrownBy(() -> keyService.getKeyDetail(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("query must not be null");

        Mockito.verifyNoInteractions(instanceService, keyClient);
    }

    @Test
    void givenUnknownInstanceId_whenScanKeys_thenEmitsInstanceNotFoundException() {
        KeyScanQuery query = new KeyScanQuery(KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, 100);
        Mockito.doThrow(new InstanceNotFoundException(INSTANCE_ID))
                .when(instanceService)
                .resolveTarget(Mockito.anyString(), Mockito.anyInt());

        StepVerifier.create(keyService.scanKeys(INSTANCE_ID, DATABASE_INDEX, query))
                .expectError(InstanceNotFoundException.class)
                .verify();

        Mockito.verifyNoInteractions(keyClient);
    }

    @Test
    void givenDownstreamConnectionFailure_whenScanKeys_thenWrapsInConnectionException() {
        ConnectionTarget resolvedTarget = new ConnectionTarget(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        KeyScanQuery query = new KeyScanQuery(KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, 100);

        Mockito.doReturn(resolvedTarget).when(instanceService).resolveTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.error(new RedisConnectionException("Connection refused")))
                .when(keyClient)
                .scanKeys(Mockito.any(ConnectionTarget.class), Mockito.any(KeyScanQuery.class));

        StepVerifier.create(keyService.scanKeys(INSTANCE_ID, DATABASE_INDEX, query))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(ConnectionException.class)
                        .hasMessageContaining("Redis connection unavailable")
                        .hasCauseInstanceOf(RedisConnectionException.class))
                .verify();
    }

    @Test
    void givenDownstreamTimeout_whenScanKeys_thenUsesSafeTimeoutReasonInConnectionException() {
        ConnectionTarget resolvedTarget = new ConnectionTarget(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        KeyScanQuery query = new KeyScanQuery(KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, 100);

        Mockito.doReturn(resolvedTarget).when(instanceService).resolveTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.error(new RedisCommandTimeoutException("Timed out")))
                .when(keyClient)
                .scanKeys(Mockito.any(ConnectionTarget.class), Mockito.any(KeyScanQuery.class));

        StepVerifier.create(keyService.scanKeys(INSTANCE_ID, DATABASE_INDEX, query))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(ConnectionException.class)
                        .hasMessageContaining("Operation timed out"))
                .verify();
    }

    @Test
    void givenDownstreamRediBoardException_whenScanKeys_thenPropagatesWithoutReWrapping() {
        ConnectionTarget resolvedTarget = new ConnectionTarget(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        KeyScanQuery query = new KeyScanQuery(KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, 100);
        ConnectionException original =
                new ConnectionException(INSTANCE_ID, "Already mapped", new IllegalStateException("root"));

        Mockito.doReturn(resolvedTarget).when(instanceService).resolveTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.error(original))
                .when(keyClient)
                .scanKeys(Mockito.any(ConnectionTarget.class), Mockito.any(KeyScanQuery.class));

        StepVerifier.create(keyService.scanKeys(INSTANCE_ID, DATABASE_INDEX, query))
                .expectErrorSatisfies(error -> Assertions.assertThat(error).isSameAs(original))
                .verify();
    }

    @Test
    void givenStringHashSetListZSetAndUnsupportedTypes_whenGetKeyDetail_thenDispatchesToMatchingStrategyOrFails() {
        ConnectionTarget resolvedTarget = new ConnectionTarget(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        KeyDetailQuery stringQuery = KeyDetailQuery.forString(SAMPLE_KEY, true);
        KeyDetailQuery hashQuery = KeyDetailQuery.of("user:1:profile", false, "0", 100, "*");
        KeyDetailQuery setQuery = KeyDetailQuery.of("user:1:roles", false, "0", 100, "*");
        KeyDetailQuery listQuery = KeyDetailQuery.of("orders:pending", false, "0", 100, "*", 0L, 50);
        KeyDetailQuery zSetQuery = KeyDetailQuery.of("leaderboard:global", false, "0", 100, "*");
        KeyDetailQuery streamQuery = KeyDetailQuery.of("events:stream", false, "0", 100, "*");

        RedisStringKeyDetail mockStringDetail = new RedisStringKeyDetail(
                SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL, 5L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "hello");
        RedisStringKeyDetail expectedStringDetail = new RedisStringKeyDetail(
                SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL, 5L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "hello");
        RedisHashKeyDetail mockHashDetail = new RedisHashKeyDetail(
                "user:1:profile", "hash", -1L, 1L, 128L, "0", false, Map.of("name", "Alice"));
        RedisHashKeyDetail expectedHashDetail = new RedisHashKeyDetail(
                "user:1:profile", "hash", -1L, 1L, 128L, "0", false, Map.of("name", "Alice"));
        RedisSetKeyDetail mockSetDetail = new RedisSetKeyDetail(
                "user:1:roles", "set", -1L, 1L, 96L, "0", false, List.of("ADMIN"));
        RedisSetKeyDetail expectedSetDetail = new RedisSetKeyDetail(
                "user:1:roles", "set", -1L, 1L, 96L, "0", false, List.of("ADMIN"));
        RedisListKeyDetail mockListDetail = new RedisListKeyDetail(
                "orders:pending", "list", -1L, 1L, 64L, 0L, 50, false, List.of("order-1"));
        RedisListKeyDetail expectedListDetail = new RedisListKeyDetail(
                "orders:pending", "list", -1L, 1L, 64L, 0L, 50, false, List.of("order-1"));
        RedisZSetKeyDetail mockZSetDetail = new RedisZSetKeyDetail(
                "leaderboard:global", "zset", -1L, 1L, 128L, "0", false, List.of(new ScoredMember("alice", 10.0)));
        RedisZSetKeyDetail expectedZSetDetail = new RedisZSetKeyDetail(
                "leaderboard:global", "zset", -1L, 1L, 128L, "0", false, List.of(new ScoredMember("alice", 10.0)));
        RedisStreamKeyDetail mockStreamDetail = new RedisStreamKeyDetail(
                "events:stream",
                "stream",
                -1L,
                1L,
                256L,
                "-",
                "+",
                null,
                false,
                List.of(new StreamEntry("1700000000000-0", Map.of("event", "created"))));
        RedisStreamKeyDetail expectedStreamDetail = new RedisStreamKeyDetail(
                "events:stream",
                "stream",
                -1L,
                1L,
                256L,
                "-",
                "+",
                null,
                false,
                List.of(new StreamEntry("1700000000000-0", Map.of("event", "created"))));

        Mockito.doReturn(resolvedTarget).when(instanceService).resolveTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(RedisDataType.STRING))
                .when(keyClient)
                .resolveKeyType(Mockito.any(ConnectionTarget.class), Mockito.eq(SAMPLE_KEY));
        Mockito.doReturn(Mono.just(RedisDataType.HASH))
                .when(keyClient)
                .resolveKeyType(Mockito.any(ConnectionTarget.class), Mockito.eq("user:1:profile"));
        Mockito.doReturn(Mono.just(RedisDataType.SET))
                .when(keyClient)
                .resolveKeyType(Mockito.any(ConnectionTarget.class), Mockito.eq("user:1:roles"));
        Mockito.doReturn(Mono.just(RedisDataType.LIST))
                .when(keyClient)
                .resolveKeyType(Mockito.any(ConnectionTarget.class), Mockito.eq("orders:pending"));
        Mockito.doReturn(Mono.just(RedisDataType.ZSET))
                .when(keyClient)
                .resolveKeyType(Mockito.any(ConnectionTarget.class), Mockito.eq("leaderboard:global"));
        Mockito.doReturn(Mono.just(RedisDataType.STREAM))
                .when(keyClient)
                .resolveKeyType(Mockito.any(ConnectionTarget.class), Mockito.eq("events:stream"));

        Mockito.doReturn(Mono.just(mockStringDetail))
                .when(keyClient)
                .getStringKey(Mockito.any(ConnectionTarget.class), Mockito.eq(SAMPLE_KEY), Mockito.eq(true));
        Mockito.doReturn(Mono.just(mockHashDetail))
                .when(hashClient)
                .getHashKey(Mockito.any(ConnectionTarget.class), Mockito.any(KeyDetailQuery.class));
        Mockito.doReturn(Mono.just(mockSetDetail))
                .when(setClient)
                .getSetKey(Mockito.any(ConnectionTarget.class), Mockito.any(KeyDetailQuery.class));
        Mockito.doReturn(Mono.just(mockListDetail))
                .when(listClient)
                .getListKey(Mockito.any(ConnectionTarget.class), Mockito.any(KeyDetailQuery.class));
        Mockito.doReturn(Mono.just(mockZSetDetail))
                .when(zSetClient)
                .getZSetKey(Mockito.any(ConnectionTarget.class), Mockito.any(KeyDetailQuery.class));
        Mockito.doReturn(Mono.just(mockStreamDetail))
                .when(streamClient)
                .getStreamKey(Mockito.any(ConnectionTarget.class), Mockito.any(KeyDetailQuery.class));

        StepVerifier.create(keyService.getKeyDetail(INSTANCE_ID, DATABASE_INDEX, stringQuery))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedStringDetail))
                .verifyComplete();
        StepVerifier.create(keyService.getKeyDetail(INSTANCE_ID, DATABASE_INDEX, hashQuery))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedHashDetail))
                .verifyComplete();
        StepVerifier.create(keyService.getKeyDetail(INSTANCE_ID, DATABASE_INDEX, setQuery))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedSetDetail))
                .verifyComplete();
        StepVerifier.create(keyService.getKeyDetail(INSTANCE_ID, DATABASE_INDEX, listQuery))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedListDetail))
                .verifyComplete();
        StepVerifier.create(keyService.getKeyDetail(INSTANCE_ID, DATABASE_INDEX, zSetQuery))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedZSetDetail))
                .verifyComplete();
        StepVerifier.create(keyService.getKeyDetail(INSTANCE_ID, DATABASE_INDEX, streamQuery))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedStreamDetail))
                .verifyComplete();

        KeyServiceImpl emptyStrategyKeyService = new KeyServiceImpl(instanceService, keyClient, List.of());
        StepVerifier.create(emptyStrategyKeyService.getKeyDetail(INSTANCE_ID, DATABASE_INDEX, streamQuery))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("detail view is not supported for this type"))
                .verify();
    }

    @Test
    void givenBlankKeyName_whenDeleteKey_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> keyService.deleteKey(INSTANCE_ID, DATABASE_INDEX, StringUtils.EMPTY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");

        Mockito.verifyNoInteractions(instanceService, keyClient);
    }

    @Test
    void givenValidWriteCommand_whenCreateAndUpdateStringKey_thenResolvesWritableTargetAndSaves() {
        ConnectionTarget writableTarget = new ConnectionTarget(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        StringKeyWriteCommand command = new StringKeyWriteCommand(SAMPLE_KEY, "val", 60L);
        RedisStringKeyDetail mockDetail = new RedisStringKeyDetail(
                SAMPLE_KEY, SAMPLE_TYPE, 60L, 3L, 48L, RedisStringKeyDetail.UTF8_ENCODING, false, "val");
        RedisStringKeyDetail expectedDetail = new RedisStringKeyDetail(
                SAMPLE_KEY, SAMPLE_TYPE, 60L, 3L, 48L, RedisStringKeyDetail.UTF8_ENCODING, false, "val");

        Mockito.doReturn(writableTarget)
                .when(instanceService)
                .resolveWritableTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(mockDetail))
                .when(keyClient)
                .setStringKey(Mockito.any(ConnectionTarget.class), Mockito.any(StringKeyWriteCommand.class));
        Mockito.doReturn(Mono.just(mockDetail))
                .when(keyClient)
                .updateStringKey(Mockito.any(ConnectionTarget.class), Mockito.any(StringKeyWriteCommand.class));

        StepVerifier.create(keyService.createStringKey(INSTANCE_ID, DATABASE_INDEX, command))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedDetail))
                .verifyComplete();
        StepVerifier.create(keyService.updateStringKey(INSTANCE_ID, DATABASE_INDEX, command))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedDetail))
                .verifyComplete();

        Mockito.verify(instanceService, Mockito.times(2)).resolveWritableTarget(INSTANCE_ID, DATABASE_INDEX);
        Mockito.verify(keyClient).setStringKey(Mockito.any(ConnectionTarget.class), Mockito.any(StringKeyWriteCommand.class));
        Mockito.verify(keyClient).updateStringKey(Mockito.any(ConnectionTarget.class), Mockito.any(StringKeyWriteCommand.class));
    }

    @Test
    void givenReadOnlyInstance_whenCreateStringKey_thenEmitsReadOnlyInstanceException() {
        StringKeyWriteCommand command = new StringKeyWriteCommand(SAMPLE_KEY, "val", null);
        Mockito.doThrow(new ReadOnlyInstanceException(INSTANCE_ID))
                .when(instanceService)
                .resolveWritableTarget(Mockito.anyString(), Mockito.anyInt());

        StepVerifier.create(keyService.createStringKey(INSTANCE_ID, DATABASE_INDEX, command))
                .expectError(ReadOnlyInstanceException.class)
                .verify();

        Mockito.verifyNoInteractions(keyClient);
    }

    @Test
    void givenExistingAndMissingKey_whenDeleteKey_thenCompletesOrEmitsKeyNotFoundException() {
        ConnectionTarget writableTarget = new ConnectionTarget(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        Mockito.doReturn(writableTarget)
                .when(instanceService)
                .resolveWritableTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(true))
                .when(keyClient)
                .deleteKey(Mockito.any(ConnectionTarget.class), Mockito.eq(SAMPLE_KEY));
        Mockito.doReturn(Mono.just(false))
                .when(keyClient)
                .deleteKey(Mockito.any(ConnectionTarget.class), Mockito.eq("missing:key"));

        StepVerifier.create(keyService.deleteKey(INSTANCE_ID, DATABASE_INDEX, SAMPLE_KEY))
                .verifyComplete();
        StepVerifier.create(keyService.deleteKey(INSTANCE_ID, DATABASE_INDEX, "missing:key"))
                .expectError(KeyNotFoundException.class)
                .verify();
    }

    @Test
    void givenValidBulkCommand_whenExecuteBulkOperation_thenResolvesWritableTargetAndReturnsResult() {
        ConnectionTarget writableTarget = new ConnectionTarget(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        BulkKeyOperationCommand command =
                new BulkKeyOperationCommand(BulkOperationType.DELETE, List.of(SAMPLE_KEY), null);
        BulkKeyOperationResult mockResult = new BulkKeyOperationResult(BulkOperationType.DELETE, 1, 1L);
        BulkKeyOperationResult expectedResult = new BulkKeyOperationResult(BulkOperationType.DELETE, 1, 1L);

        Mockito.doReturn(writableTarget)
                .when(instanceService)
                .resolveWritableTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(mockResult))
                .when(keyClient)
                .executeBulkOperation(Mockito.any(ConnectionTarget.class), Mockito.any(BulkKeyOperationCommand.class));

        StepVerifier.create(keyService.executeBulkOperation(INSTANCE_ID, DATABASE_INDEX, command))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();
    }
}
