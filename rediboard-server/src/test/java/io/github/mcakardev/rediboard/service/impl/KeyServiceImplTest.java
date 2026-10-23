package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisKeyClient;
import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.lettuce.core.RedisConnectionException;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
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

    @InjectMocks
    private KeyServiceImpl keyService;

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
    void givenNullQuery_whenScanKeys_thenThrowsNullPointerException() {
        Assertions.assertThatThrownBy(() -> keyService.scanKeys(INSTANCE_ID, DATABASE_INDEX, null))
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
                        .hasMessageContaining("Connection refused"))
                .verify();
    }

    @Test
    void givenDownstreamFailureWithoutMessage_whenScanKeys_thenUsesExceptionSimpleNameInConnectionException() {
        ConnectionTarget resolvedTarget = new ConnectionTarget(
                "Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        KeyScanQuery query = new KeyScanQuery(KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, 100);

        Mockito.doReturn(resolvedTarget).when(instanceService).resolveTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.error(new RedisConnectionException(null)))
                .when(keyClient)
                .scanKeys(Mockito.any(ConnectionTarget.class), Mockito.any(KeyScanQuery.class));

        StepVerifier.create(keyService.scanKeys(INSTANCE_ID, DATABASE_INDEX, query))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(ConnectionException.class)
                        .hasMessageContaining("RedisConnectionException"))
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
}
