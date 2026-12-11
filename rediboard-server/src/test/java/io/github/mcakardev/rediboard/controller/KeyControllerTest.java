package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.GlobalExceptionHandler;
import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.exception.KeyAlreadyExistsException;
import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.exception.ReadOnlyInstanceException;
import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationCommand;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.domain.StringKeyWriteCommand;
import io.github.mcakardev.rediboard.model.dto.request.BulkKeyOperationRequest;
import io.github.mcakardev.rediboard.model.dto.request.CreateStringKeyRequest;
import io.github.mcakardev.rediboard.model.dto.request.UpdateStringKeyRequest;
import io.github.mcakardev.rediboard.model.dto.response.BulkKeyOperationResponse;
import io.github.mcakardev.rediboard.model.dto.response.ErrorResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeyScanResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeySummaryResponse;
import io.github.mcakardev.rediboard.model.dto.response.StringKeyDetailResponse;
import io.github.mcakardev.rediboard.model.enums.BulkOperationType;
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
    private static final String SINGLE_KEY_URI = "/api/instances/local-redis/databases/0/key";
    private static final String BULK_KEYS_URI = "/api/instances/local-redis/databases/0/keys/bulk";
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
        KeyScanQuery expectedQuery = new KeyScanQuery("user:*", "*:temp", RedisDataType.HASH, "42", 25);

        Mockito.doReturn(Mono.just(mockPage))
                .when(keyService)
                .scanKeys(Mockito.anyString(), Mockito.anyInt(), Mockito.any(KeyScanQuery.class));
        Mockito.doReturn(mockResponse).when(keyMapper).toKeyScanResponse(Mockito.any(KeyScanPage.class));

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path(KEYS_URI)
                        .queryParam("pattern", "user:*")
                        .queryParam("excludePattern", "*:temp")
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

    @Test
    void givenExistingKeyName_whenGetKey_thenReturns200WithDetailResponse() {
        RedisStringKeyDetail mockDetail = new RedisStringKeyDetail(
                "session:abc", "string", 120L, 5L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "hello");
        StringKeyDetailResponse mockResponse = new StringKeyDetailResponse(
                "session:abc", "string", 120L, 5L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "hello");
        StringKeyDetailResponse expectedResponse = new StringKeyDetailResponse(
                "session:abc", "string", 120L, 5L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "hello");
        KeyDetailQuery expectedQuery = KeyDetailQuery.of("session:abc", true, "0", 100, "*");

        Mockito.doReturn(Mono.just(mockDetail))
                .when(keyService)
                .getKeyDetail(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(KeyDetailQuery.class));
        Mockito.doReturn(mockResponse)
                .when(keyMapper)
                .toKeyDetailResponse(Mockito.any(RedisKeyDetail.class));

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path(SINGLE_KEY_URI)
                        .queryParam("name", "session:abc")
                        .queryParam("force", "true")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(StringKeyDetailResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));

        ArgumentCaptor<KeyDetailQuery> queryCaptor = ArgumentCaptor.forClass(KeyDetailQuery.class);
        Mockito.verify(keyService).getKeyDetail(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), queryCaptor.capture());
        Assertions.assertThat(queryCaptor.getValue()).usingRecursiveComparison().isEqualTo(expectedQuery);

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path(SINGLE_KEY_URI)
                        .queryParam("name", "session:abc")
                        .queryParam("offset", "25")
                        .queryParam("limit", "50")
                        .queryParam("start", "1700000000000-0")
                        .queryParam("end", "1700000009999-0")
                        .build())
                .exchange()
                .expectStatus()
                .isOk();

        ArgumentCaptor<KeyDetailQuery> secondQueryCaptor = ArgumentCaptor.forClass(KeyDetailQuery.class);
        Mockito.verify(keyService, Mockito.times(2))
                .getKeyDetail(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), secondQueryCaptor.capture());
        Assertions.assertThat(secondQueryCaptor.getAllValues().get(1))
                .usingRecursiveComparison()
                .isEqualTo(KeyDetailQuery.of(
                        "session:abc", false, "0", 100, "*", 25L, 50, "1700000000000-0", "1700000009999-0"));
    }

    @Test
    void givenMissingKey_whenGetKey_thenReturns404KeyNotFound() {
        Mockito.doReturn(Mono.error(new KeyNotFoundException("missing:key")))
                .when(keyService)
                .getKeyDetail(Mockito.anyString(), Mockito.anyInt(), Mockito.any(KeyDetailQuery.class));

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path(SINGLE_KEY_URI)
                        .queryParam("name", "missing:key")
                        .build())
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody(ErrorResponse.class)
                .value(error -> Assertions.assertThat(error.error()).isEqualTo(ErrorCode.KEY_NOT_FOUND.name()));
    }

    @Test
    void givenValidCreateStringKeyRequest_whenPostKeys_thenReturns201Created() {
        CreateStringKeyRequest request = new CreateStringKeyRequest("session:new", "string", "token", 300L);
        RedisStringKeyDetail mockDetail = new RedisStringKeyDetail(
                "session:new", "string", 300L, 5L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "token");
        StringKeyDetailResponse mockResponse = new StringKeyDetailResponse(
                "session:new", "string", 300L, 5L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "token");
        StringKeyDetailResponse expectedResponse = new StringKeyDetailResponse(
                "session:new", "string", 300L, 5L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "token");

        Mockito.doReturn(Mono.just(mockDetail))
                .when(keyService)
                .createStringKey(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(StringKeyWriteCommand.class));
        Mockito.doReturn(mockResponse)
                .when(keyMapper)
                .toStringKeyDetailResponse(Mockito.any(RedisStringKeyDetail.class));

        webTestClient
                .post()
                .uri(KEYS_URI)
                .bodyValue(request)
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(StringKeyDetailResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));
    }

    @Test
    void givenExistingKey_whenPostKeys_thenReturns409KeyAlreadyExists() {
        CreateStringKeyRequest request = new CreateStringKeyRequest("session:existing", "string", "token", null);
        Mockito.doReturn(Mono.error(new KeyAlreadyExistsException("session:existing")))
                .when(keyService)
                .createStringKey(
                        Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(StringKeyWriteCommand.class));

        webTestClient
                .post()
                .uri(KEYS_URI)
                .bodyValue(request)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody(ErrorResponse.class)
                .value(error -> Assertions.assertThat(error.error()).isEqualTo(ErrorCode.KEY_ALREADY_EXISTS.name()));
    }

    @Test
    void givenReadOnlyInstance_whenUpdateKey_thenReturns403BlockedCommand() {
        UpdateStringKeyRequest request = new UpdateStringKeyRequest("updated", 60L);
        Mockito.doReturn(Mono.error(new ReadOnlyInstanceException(INSTANCE_ID)))
                .when(keyService)
                .updateStringKey(Mockito.anyString(), Mockito.anyInt(), Mockito.any(StringKeyWriteCommand.class));

        webTestClient
                .put()
                .uri(uriBuilder -> uriBuilder
                        .path(SINGLE_KEY_URI)
                        .queryParam("name", "session:abc")
                        .build())
                .bodyValue(request)
                .exchange()
                .expectStatus()
                .isForbidden()
                .expectBody(ErrorResponse.class)
                .value(error -> Assertions.assertThat(error.error()).isEqualTo(ErrorCode.BLOCKED_COMMAND.name()));
    }

    @Test
    void givenExistingKey_whenDeleteKey_thenReturns204NoContent() {
        Mockito.doReturn(Mono.empty())
                .when(keyService)
                .deleteKey(INSTANCE_ID, DATABASE_INDEX, "session:abc");

        webTestClient
                .delete()
                .uri(uriBuilder -> uriBuilder
                        .path(SINGLE_KEY_URI)
                        .queryParam("name", "session:abc")
                        .build())
                .exchange()
                .expectStatus()
                .isNoContent();
    }

    @Test
    void givenValidBulkRequest_whenPostBulkKeys_thenReturns200WithBulkOperationResponse() {
        BulkKeyOperationRequest request = new BulkKeyOperationRequest("DELETE", List.of("k1", "k2"), null);
        BulkKeyOperationResult mockResult = new BulkKeyOperationResult(BulkOperationType.DELETE, 2, 2L);
        BulkKeyOperationResponse mockResponse = new BulkKeyOperationResponse(BulkOperationType.DELETE, 2, 2L);
        BulkKeyOperationResponse expectedResponse = new BulkKeyOperationResponse(BulkOperationType.DELETE, 2, 2L);

        Mockito.doReturn(Mono.just(mockResult))
                .when(keyService)
                .executeBulkOperation(
                        Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(BulkKeyOperationCommand.class));
        Mockito.doReturn(mockResponse)
                .when(keyMapper)
                .toBulkKeyOperationResponse(Mockito.any(BulkKeyOperationResult.class));

        webTestClient
                .post()
                .uri(BULK_KEYS_URI)
                .bodyValue(request)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(BulkKeyOperationResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));
    }
}
