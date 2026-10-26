package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.exception.GlobalExceptionHandler;
import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.HashFieldDeleteCommand;
import io.github.mcakardev.rediboard.model.domain.HashFieldWriteCommand;
import io.github.mcakardev.rediboard.model.domain.SetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.SetMembersWriteCommand;
import io.github.mcakardev.rediboard.model.dto.request.AddSetMembersRequest;
import io.github.mcakardev.rediboard.model.dto.request.UpsertHashFieldRequest;
import io.github.mcakardev.rediboard.model.dto.response.CollectionMutationResponse;
import io.github.mcakardev.rediboard.service.HashKeyService;
import io.github.mcakardev.rediboard.service.SetKeyService;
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

@WebFluxTest(controllers = {HashKeyController.class, SetKeyController.class})
@Import(GlobalExceptionHandler.class)
class HashAndSetKeyControllerTest {

    private static final String INSTANCE_ID = "local-redis";
    private static final int DATABASE_INDEX = 0;
    private static final String HASH_FIELDS_URI = "/api/instances/local-redis/databases/0/key/hash/fields";
    private static final String SET_MEMBERS_URI = "/api/instances/local-redis/databases/0/key/set/members";
    private static final String HASH_KEY = "user:101:profile";
    private static final String SET_KEY = "user:101:roles";

    private final WebTestClient webTestClient;

    @MockitoBean
    private HashKeyService hashKeyService;

    @MockitoBean
    private SetKeyService setKeyService;

    @MockitoBean
    private KeyMapper keyMapper;

    @Autowired
    HashAndSetKeyControllerTest(WebTestClient webTestClient) {
        this.webTestClient = webTestClient;
    }

    @Test
    void givenValidUpsertAndDeleteHashFieldRequests_whenExecute_thenReturns200WithMutationResponse() {
        UpsertHashFieldRequest upsertRequest = new UpsertHashFieldRequest("email", "a@b.com");
        CollectionMutationResult mockResult = new CollectionMutationResult(HASH_KEY, 1L);
        CollectionMutationResponse mockResponse = new CollectionMutationResponse(HASH_KEY, 1L);
        CollectionMutationResponse expectedResponse = new CollectionMutationResponse(HASH_KEY, 1L);

        Mockito.doReturn(Mono.just(mockResult))
                .when(hashKeyService)
                .upsertField(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(HashFieldWriteCommand.class));
        Mockito.doReturn(Mono.just(mockResult))
                .when(hashKeyService)
                .deleteField(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(HashFieldDeleteCommand.class));
        Mockito.doReturn(mockResponse)
                .when(keyMapper)
                .toCollectionMutationResponse(Mockito.any(CollectionMutationResult.class));

        webTestClient
                .put()
                .uri(uriBuilder -> uriBuilder.path(HASH_FIELDS_URI).queryParam("name", HASH_KEY).build())
                .bodyValue(upsertRequest)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CollectionMutationResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));

        webTestClient
                .delete()
                .uri(uriBuilder -> uriBuilder
                        .path(HASH_FIELDS_URI)
                        .queryParam("name", HASH_KEY)
                        .queryParam("field", "email")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CollectionMutationResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));
    }

    @Test
    void givenValidAddAndRemoveSetMemberRequests_whenExecute_thenReturns200WithMutationResponse() {
        AddSetMembersRequest addRequest = new AddSetMembersRequest(List.of("ADMIN"));
        CollectionMutationResult mockResult = new CollectionMutationResult(SET_KEY, 1L);
        CollectionMutationResponse mockResponse = new CollectionMutationResponse(SET_KEY, 1L);
        CollectionMutationResponse expectedResponse = new CollectionMutationResponse(SET_KEY, 1L);

        Mockito.doReturn(Mono.just(mockResult))
                .when(setKeyService)
                .addMembers(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(SetMembersWriteCommand.class));
        Mockito.doReturn(Mono.just(mockResult))
                .when(setKeyService)
                .removeMember(Mockito.eq(INSTANCE_ID), Mockito.eq(DATABASE_INDEX), Mockito.any(SetMemberRemoveCommand.class));
        Mockito.doReturn(mockResponse)
                .when(keyMapper)
                .toCollectionMutationResponse(Mockito.any(CollectionMutationResult.class));

        webTestClient
                .post()
                .uri(uriBuilder -> uriBuilder.path(SET_MEMBERS_URI).queryParam("name", SET_KEY).build())
                .bodyValue(addRequest)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CollectionMutationResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));

        webTestClient
                .delete()
                .uri(uriBuilder -> uriBuilder
                        .path(SET_MEMBERS_URI)
                        .queryParam("name", SET_KEY)
                        .queryParam("member", "ADMIN")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(CollectionMutationResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));
    }
}
