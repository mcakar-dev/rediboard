package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.exception.GlobalExceptionHandler;
import io.github.mcakardev.rediboard.exception.SavedViewNotFoundException;
import io.github.mcakardev.rediboard.mapper.SavedViewMapper;
import io.github.mcakardev.rediboard.model.domain.CreateSavedViewCommand;
import io.github.mcakardev.rediboard.model.domain.SavedView;
import io.github.mcakardev.rediboard.model.dto.request.CreateSavedViewRequest;
import io.github.mcakardev.rediboard.model.dto.response.ErrorResponse;
import io.github.mcakardev.rediboard.model.dto.response.SavedViewResponse;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.github.mcakardev.rediboard.service.ViewService;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@WebFluxTest(ViewController.class)
@Import(GlobalExceptionHandler.class)
class ViewControllerTest {

    private static final String VIEWS_URI = "/api/views";
    private static final String SINGLE_VIEW_URI = "/api/views/active-sessions";
    private static final String VIEW_ID = "active-sessions";
    private static final String VIEW_NAME = "Active Sessions";
    private static final String INSTANCE_ID = "local-redis";

    private final WebTestClient webTestClient;

    @MockitoBean
    private ViewService viewService;

    @MockitoBean
    private SavedViewMapper savedViewMapper;

    @Autowired
    ViewControllerTest(WebTestClient webTestClient) {
        this.webTestClient = webTestClient;
    }

    @Test
    void givenSavedViews_whenGetAndPostViews_thenReturnsExpectedResponses() {
        SavedView domainView = SavedView.builder()
                .id(VIEW_ID)
                .name(VIEW_NAME)
                .instanceId(INSTANCE_ID)
                .database(0)
                .pattern("session:*")
                .excludePattern("session:*:expired")
                .type(RedisDataType.STRING)
                .columns(List.of("key", "type", "ttl", "size"))
                .build();
        SavedViewResponse mockResponse = new SavedViewResponse(
                VIEW_ID,
                VIEW_NAME,
                INSTANCE_ID,
                0,
                "session:*",
                "session:*:expired",
                "string",
                List.of("key", "type", "ttl", "size"));
        SavedViewResponse expectedResponse = new SavedViewResponse(
                VIEW_ID,
                VIEW_NAME,
                INSTANCE_ID,
                0,
                "session:*",
                "session:*:expired",
                "string",
                List.of("key", "type", "ttl", "size"));

        Mockito.doReturn(Flux.just(domainView)).when(viewService).listViews();
        Mockito.doReturn(Mono.just(domainView))
                .when(viewService)
                .createView(Mockito.any(CreateSavedViewCommand.class));
        Mockito.doReturn(mockResponse).when(savedViewMapper).toSavedViewResponse(Mockito.any(SavedView.class));

        webTestClient
                .get()
                .uri(VIEWS_URI)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBodyList(SavedViewResponse.class)
                .value(list -> Assertions.assertThat(list)
                        .usingRecursiveComparison()
                        .isEqualTo(List.of(expectedResponse)));

        CreateSavedViewRequest request = new CreateSavedViewRequest(
                VIEW_NAME,
                INSTANCE_ID,
                0,
                "session:*",
                "session:*:expired",
                "string",
                List.of("key", "type", "ttl", "size"));

        webTestClient
                .post()
                .uri(VIEWS_URI)
                .bodyValue(request)
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(SavedViewResponse.class)
                .value(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResponse));

        ArgumentCaptor<CreateSavedViewCommand> commandCaptor = ArgumentCaptor.forClass(CreateSavedViewCommand.class);
        Mockito.verify(viewService).createView(commandCaptor.capture());
        Assertions.assertThat(commandCaptor.getValue().name()).isEqualTo(VIEW_NAME);
    }

    @Test
    void givenExistingOrMissingView_whenDeleteView_thenReturns204Or404() {
        Mockito.doReturn(Mono.empty()).when(viewService).deleteView(VIEW_ID);

        webTestClient
                .delete()
                .uri(SINGLE_VIEW_URI)
                .exchange()
                .expectStatus()
                .isNoContent();

        Mockito.doReturn(Mono.error(new SavedViewNotFoundException(VIEW_ID)))
                .when(viewService)
                .deleteView(VIEW_ID);

        webTestClient
                .delete()
                .uri(SINGLE_VIEW_URI)
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody(ErrorResponse.class)
                .value(error -> Assertions.assertThat(error.error()).isEqualTo(ErrorCode.VIEW_NOT_FOUND.name()));
    }
}
