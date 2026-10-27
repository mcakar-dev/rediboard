package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.exception.GlobalExceptionHandler;
import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ListElementRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementSetCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementsPushCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberWriteCommand;
import io.github.mcakardev.rediboard.model.dto.request.PushListElementsRequest;
import io.github.mcakardev.rediboard.model.dto.request.UpdateListElementRequest;
import io.github.mcakardev.rediboard.model.dto.request.UpsertZSetMemberRequest;
import io.github.mcakardev.rediboard.model.dto.response.CollectionMutationResponse;
import io.github.mcakardev.rediboard.service.ListKeyService;
import io.github.mcakardev.rediboard.service.ZSetKeyService;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(controllers = {ListKeyController.class, ZSetKeyController.class})
@Import(GlobalExceptionHandler.class)
class ListAndZSetKeyControllerTest {

    private static final String INSTANCE_ID = "local-redis";
    private static final int DATABASE_INDEX = 0;
    private static final String LIST_ELEMENTS_URI = "/api/instances/local-redis/databases/0/key/list/elements";
    private static final String ZSET_MEMBERS_URI = "/api/instances/local-redis/databases/0/key/zset/members";
    private static final String LIST_KEY = "jobs:pending";
    private static final String ZSET_KEY = "leaderboard:global";

    private final WebTestClient webTestClient;

    @MockitoBean
    private ListKeyService listKeyService;

    @MockitoBean
    private ZSetKeyService zSetKeyService;

    @MockitoBean
    private KeyMapper keyMapper;

    @Autowired
    ListAndZSetKeyControllerTest(WebTestClient webTestClient) {
        this.webTestClient = webTestClient;
    }

    @Test
    void givenValidPushSetAndRemoveListRequests_whenExecute_thenReturns200WithMutationResponse() {
        PushListElementsRequest pushRequest = new PushListElementsRequest("HEAD", List.of("job-1"));
        UpdateListElementRequest setRequest = new UpdateListElementRequest(0L, "job-updated");
        CollectionMutationResult mockResult = new CollectionMutationResult(LIST_KEY, 1L);
        CollectionMutationResponse mockResponse = new CollectionMutationResponse(LIST_KEY, 1L);
        CollectionMutationResponse expectedResponse = new CollectionMutationResponse(LIST_KEY, 1L);

        Mockito.doReturn(Mono.just(mockResult))
                .when(listKeyService)
                .pushElements(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(ListElementsPushCommand.class));
        Mockito.doReturn(Mono.just(mockResult))
                .when(listKeyService)
                .setElementAtIndex(
                        Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(ListElementSetCommand.class));
        Mockito.doReturn(Mono.just(mockResult))
                .when(listKeyService)
                .removeElements(
                        Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(ListElementRemoveCommand.class));
        Mockito.doReturn(mockResponse)
                .when(keyMapper)
                .toCollectionMutationResponse(Mockito.any(CollectionMutationResult.class));

        webTestClient
                .post()
                .uri(uriBuilder -> uriBuilder.path(LIST_ELEMENTS_URI).queryParam("name", LIST_KEY).build())
                .bodyValue(pushRequest)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CollectionMutationResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));

        webTestClient
                .put()
                .uri(uriBuilder -> uriBuilder.path(LIST_ELEMENTS_URI).queryParam("name", LIST_KEY).build())
                .bodyValue(setRequest)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CollectionMutationResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));

        webTestClient
                .delete()
                .uri(uriBuilder -> uriBuilder
                        .path(LIST_ELEMENTS_URI)
                        .queryParam("name", LIST_KEY)
                        .queryParam("value", "job-1")
                        .queryParam("count", "1")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CollectionMutationResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));
    }

    @Test
    void givenValidUpsertAndRemoveZSetMemberRequests_whenExecute_thenReturns200WithMutationResponse() {
        UpsertZSetMemberRequest upsertRequest = new UpsertZSetMemberRequest("alice", 42.5);
        CollectionMutationResult mockResult = new CollectionMutationResult(ZSET_KEY, 1L);
        CollectionMutationResponse mockResponse = new CollectionMutationResponse(ZSET_KEY, 1L);
        CollectionMutationResponse expectedResponse = new CollectionMutationResponse(ZSET_KEY, 1L);

        Mockito.doReturn(Mono.just(mockResult))
                .when(zSetKeyService)
                .upsertMember(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(ZSetMemberWriteCommand.class));
        Mockito.doReturn(Mono.just(mockResult))
                .when(zSetKeyService)
                .removeMember(
                        Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(ZSetMemberRemoveCommand.class));
        Mockito.doReturn(mockResponse)
                .when(keyMapper)
                .toCollectionMutationResponse(Mockito.any(CollectionMutationResult.class));

        webTestClient
                .put()
                .uri(uriBuilder -> uriBuilder.path(ZSET_MEMBERS_URI).queryParam("name", ZSET_KEY).build())
                .bodyValue(upsertRequest)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CollectionMutationResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));

        webTestClient
                .delete()
                .uri(uriBuilder -> uriBuilder
                        .path(ZSET_MEMBERS_URI)
                        .queryParam("name", ZSET_KEY)
                        .queryParam("member", "alice")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CollectionMutationResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));
    }
}
