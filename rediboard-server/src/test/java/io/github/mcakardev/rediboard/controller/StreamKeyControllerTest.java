package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.exception.GlobalExceptionHandler;
import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.StreamEntryCreatedResult;
import io.github.mcakardev.rediboard.model.domain.StreamEntryRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.StreamEntryWriteCommand;
import io.github.mcakardev.rediboard.model.dto.request.CreateStreamEntryRequest;
import io.github.mcakardev.rediboard.model.dto.response.CollectionMutationResponse;
import io.github.mcakardev.rediboard.model.dto.response.StreamEntryCreatedResponse;
import io.github.mcakardev.rediboard.service.StreamKeyService;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(controllers = StreamKeyController.class)
@Import(GlobalExceptionHandler.class)
class StreamKeyControllerTest {

    private static final String INSTANCE_ID = "local-redis";
    private static final int DATABASE_INDEX = 0;
    private static final String STREAM_ENTRIES_URI = "/api/instances/local-redis/databases/0/key/stream/entries";
    private static final String STREAM_KEY = "events:orders";

    private final WebTestClient webTestClient;

    @MockitoBean
    private StreamKeyService streamKeyService;

    @MockitoBean
    private KeyMapper keyMapper;

    @Autowired
    StreamKeyControllerTest(WebTestClient webTestClient) {
        this.webTestClient = webTestClient;
    }

    @Test
    void givenValidAddAndDeleteStreamEntryRequests_whenExecute_thenReturns200WithResponses() {
        CreateStreamEntryRequest addRequest =
                new CreateStreamEntryRequest("*", Map.of("orderId", "101", "status", "CREATED"));
        StreamEntryCreatedResult mockCreatedResult =
                new StreamEntryCreatedResult(STREAM_KEY, "1700000000000-0");
        StreamEntryCreatedResponse mockCreatedResp =
                new StreamEntryCreatedResponse(STREAM_KEY, "1700000000000-0");
        StreamEntryCreatedResponse expectedCreatedResp =
                new StreamEntryCreatedResponse(STREAM_KEY, "1700000000000-0");
        CollectionMutationResult mockDeleteResult = new CollectionMutationResult(STREAM_KEY, 1L);
        CollectionMutationResponse mockDeleteResp = new CollectionMutationResponse(STREAM_KEY, 1L);
        CollectionMutationResponse expectedDeleteResp = new CollectionMutationResponse(STREAM_KEY, 1L);

        Mockito.doReturn(Mono.just(mockCreatedResult))
                .when(streamKeyService)
                .addEntry(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(StreamEntryWriteCommand.class));
        Mockito.doReturn(mockCreatedResp)
                .when(keyMapper)
                .toStreamEntryCreatedResponse(Mockito.any(StreamEntryCreatedResult.class));
        Mockito.doReturn(Mono.just(mockDeleteResult))
                .when(streamKeyService)
                .deleteEntry(
                        Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(StreamEntryRemoveCommand.class));
        Mockito.doReturn(mockDeleteResp)
                .when(keyMapper)
                .toCollectionMutationResponse(Mockito.any(CollectionMutationResult.class));

        webTestClient
                .post()
                .uri(uriBuilder -> uriBuilder.path(STREAM_ENTRIES_URI).queryParam("name", STREAM_KEY).build())
                .bodyValue(addRequest)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(StreamEntryCreatedResponse.class)
                .value(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedCreatedResp));

        webTestClient
                .delete()
                .uri(uriBuilder -> uriBuilder
                        .path(STREAM_ENTRIES_URI)
                        .queryParam("name", STREAM_KEY)
                        .queryParam("id", "1700000000000-0")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CollectionMutationResponse.class)
                .value(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedDeleteResp));
    }
}
