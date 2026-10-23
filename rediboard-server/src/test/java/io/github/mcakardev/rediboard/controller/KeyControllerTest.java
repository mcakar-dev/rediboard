package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.GlobalExceptionHandler;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.dto.response.ErrorResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeyScanResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeySummaryResponse;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.github.mcakardev.rediboard.service.KeyService;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(KeyController.class)
@Import(GlobalExceptionHandler.class)
class KeyControllerTest {

    private static final String INSTANCE_ID = "local-redis";
    private static final int DATABASE_INDEX = 0;
    private static final String KEYS_URI = "/api/instances/local-redis/databases/0/keys";
    private static final String SAMPLE_KEY = "user:101:profile";
    private static final String SAMPLE_TYPE = "hash";
    private static final long SAMPLE_TTL = 3600L;
    private static final String NEXT_CURSOR = "17";
    private static final long TOTAL_ESTIMATE = 15234L;

    private final WebTestClient webTestClient;

    @MockitoBean
    private KeyService keyService;

    @MockitoBean
    private KeyMapper keyMapper;

    @Autowired
    KeyControllerTest(WebTestClient webTestClient) {
        this.webTestClient = webTestClient;
    }

    @Test
    void givenDefaultQueryParameters_whenGetKeys_thenReturns200WithMappedResponse() {
        KeyScanPage mockPage = new KeyScanPage(
                NEXT_CURSOR,
                true,
                TOTAL_ESTIMATE,
                List.of(new RedisKeySummary(SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL)));
        KeyScanPage expectedPage = new KeyScanPage(
                NEXT_CURSOR,
                true,
                TOTAL_ESTIMATE,
                List.of(new RedisKeySummary(SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL)));
        KeyScanResponse mockResponse = new KeyScanResponse(
                NEXT_CURSOR,
                true,
                TOTAL_ESTIMATE,
                List.of(new KeySummaryResponse(SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL)));
        KeyScanResponse expectedResponse = new KeyScanResponse(
                NEXT_CURSOR,
                true,
                TOTAL_ESTIMATE,
                List.of(new KeySummaryResponse(SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL)));
        KeyScanQuery expectedQuery = new KeyScanQuery(
                KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, KeyScanQuery.DEFAULT_COUNT);

        Mockito.doReturn(Mono.just(mockPage))
                .when(keyService)
                .scanKeys(Mockito.anyString(), Mockito.anyInt(), Mockito.any(KeyScanQuery.class));
        Mockito.doReturn(mockResponse).when(keyMapper).toKeyScanResponse(Mockito.any(KeyScanPage.class));

        webTestClient
                .get()
                .uri(KEYS_URI)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(KeyScanResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));

        ArgumentCaptor<KeyScanQuery> queryCaptor = ArgumentCaptor.forClass(KeyScanQuery.class);
        Mockito.verify(keyService).scanKeys(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), queryCaptor.capture());
        Assertions.assertThat(queryCaptor.getValue()).usingRecursiveComparison().isEqualTo(expectedQuery);

        ArgumentCaptor<KeyScanPage> pageCaptor = ArgumentCaptor.forClass(KeyScanPage.class);
        Mockito.verify(keyMapper).toKeyScanResponse(pageCaptor.capture());
        Assertions.assertThat(pageCaptor.getValue()).usingRecursiveComparison().isEqualTo(expectedPage);
    }

    @Test
    void givenExplicitPatternTypeCursorAndCount_whenGetKeys_thenPassesNormalizedQueryToService() {
        KeyScanPage mockPage = new KeyScanPage(KeyScanQuery.INITIAL_CURSOR, false, 0L, List.of());
        KeyScanResponse mockResponse = new KeyScanResponse(KeyScanQuery.INITIAL_CURSOR, false, 0L, List.of());
        KeyScanQuery expectedQuery = new KeyScanQuery("user:*", RedisDataType.HASH, "42", 25);

        Mockito.doReturn(Mono.just(mockPage))
                .when(keyService)
                .scanKeys(Mockito.anyString(), Mockito.anyInt(), Mockito.any(KeyScanQuery.class));
        Mockito.doReturn(mockResponse).when(keyMapper).toKeyScanResponse(Mockito.any(KeyScanPage.class));

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path(KEYS_URI)
                        .queryParam("pattern", "user:*")
                        .queryParam("type", "hash")
                        .queryParam("cursor", "42")
                        .queryParam("count", "25")
                        .build())
                .exchange()
                .expectStatus()
                .isOk();

        ArgumentCaptor<KeyScanQuery> queryCaptor = ArgumentCaptor.forClass(KeyScanQuery.class);
        Mockito.verify(keyService).scanKeys(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), queryCaptor.capture());
        Assertions.assertThat(queryCaptor.getValue()).usingRecursiveComparison().isEqualTo(expectedQuery);
    }

    @Test
    void givenInvalidTypeQueryParameter_whenGetKeys_thenReturns400InvalidRequest() {
        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path(KEYS_URI)
                        .queryParam("type", "invalid-type")
                        .build())
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody(ErrorResponse.class)
                .value(error -> {
                    Assertions.assertThat(error.error()).isEqualTo(ErrorCode.INVALID_REQUEST.name());
                    Assertions.assertThat(error.path()).isEqualTo(KEYS_URI);
                });

        Mockito.verifyNoInteractions(keyService, keyMapper);
    }

    @Test
    void givenUnknownInstance_whenGetKeys_thenReturns404InstanceNotFound() {
        Mockito.doReturn(Mono.error(new InstanceNotFoundException(INSTANCE_ID)))
                .when(keyService)
                .scanKeys(Mockito.anyString(), Mockito.anyInt(), Mockito.any(KeyScanQuery.class));

        webTestClient
                .get()
                .uri(KEYS_URI)
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody(ErrorResponse.class)
                .value(error -> Assertions.assertThat(error.error()).isEqualTo(ErrorCode.INSTANCE_NOT_FOUND.name()));
    }

    @Test
    void givenDownstreamConnectionFailure_whenGetKeys_thenReturns503ConnectionFailed() {
        Mockito.doReturn(Mono.error(new ConnectionException(INSTANCE_ID, "Timed out", new IllegalStateException())))
                .when(keyService)
                .scanKeys(Mockito.anyString(), Mockito.anyInt(), Mockito.any(KeyScanQuery.class));

        webTestClient
                .get()
                .uri(KEYS_URI)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody(ErrorResponse.class)
                .value(error -> Assertions.assertThat(error.error()).isEqualTo(ErrorCode.CONNECTION_FAILED.name()));
    }
}
