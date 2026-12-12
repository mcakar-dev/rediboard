package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.exception.InstanceNotFoundException;
import io.github.mcakardev.rediboard.exception.SavedViewNotFoundException;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.CreateSavedViewCommand;
import io.github.mcakardev.rediboard.model.domain.SavedView;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.github.mcakardev.rediboard.repository.SavedViewRepository;
import io.github.mcakardev.rediboard.service.InstanceService;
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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class ViewServiceImplTest {

    private static final String VIEW_ID = "active-sessions-12345678";
    private static final String VIEW_NAME = "Active Sessions";
    private static final String INSTANCE_ID = "local-redis";
    private static final int DATABASE_INDEX = 0;

    @Mock
    private SavedViewRepository savedViewRepository;

    @Mock
    private InstanceService instanceService;

    @InjectMocks
    private ViewServiceImpl viewService;

    @Test
    void givenExistingViewsAndCreateCommand_whenListAndCreateView_thenDelegatesToRepositoryWithUniqueSlugId() {
        SavedView mockView = SavedView.builder()
                .id(VIEW_ID)
                .name(VIEW_NAME)
                .instanceId(INSTANCE_ID)
                .database(DATABASE_INDEX)
                .pattern("session:*")
                .excludePattern("session:*:expired")
                .type(RedisDataType.STRING)
                .columns(List.of("key", "ttl"))
                .build();
        SavedView expectedView = SavedView.builder()
                .id(VIEW_ID)
                .name(VIEW_NAME)
                .instanceId(INSTANCE_ID)
                .database(DATABASE_INDEX)
                .pattern("session:*")
                .excludePattern("session:*:expired")
                .type(RedisDataType.STRING)
                .columns(List.of("key", "ttl"))
                .build();

        ConnectionTarget resolvedTarget =
                new ConnectionTarget("Local Redis", "localhost", 6379, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        Mockito.doReturn(resolvedTarget)
                .when(instanceService)
                .resolveTarget(INSTANCE_ID, DATABASE_INDEX);
        Mockito.doReturn(Mono.just(true))
                .when(savedViewRepository)
                .saveIfUnderLimit(Mockito.any(SavedView.class), Mockito.eq(ViewServiceImpl.MAX_SAVED_VIEWS));
        Mockito.doReturn(Flux.just(mockView)).when(savedViewRepository).findAll();

        StepVerifier.create(viewService.listViews())
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedView))
                .verifyComplete();

        CreateSavedViewCommand command = new CreateSavedViewCommand(
                VIEW_NAME,
                INSTANCE_ID,
                DATABASE_INDEX,
                "session:*",
                "session:*:expired",
                RedisDataType.STRING,
                List.of("key", "ttl"));

        StepVerifier.create(viewService.createView(command))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.id()).matches("^active-sessions-[0-9a-f]{8}$");
                    Assertions.assertThat(actual.name()).isEqualTo(VIEW_NAME);
                    Assertions.assertThat(actual.instanceId()).isEqualTo(INSTANCE_ID);
                })
                .verifyComplete();

        ArgumentCaptor<SavedView> viewCaptor = ArgumentCaptor.forClass(SavedView.class);
        Mockito.verify(savedViewRepository)
                .saveIfUnderLimit(viewCaptor.capture(), Mockito.eq(ViewServiceImpl.MAX_SAVED_VIEWS));
        Assertions.assertThat(viewCaptor.getValue().id()).matches("^active-sessions-[0-9a-f]{8}$");
        Assertions.assertThat(ViewServiceImpl.generateViewId(VIEW_NAME))
                .isNotEqualTo(ViewServiceImpl.generateViewId(VIEW_NAME));
    }

    @Test
    void givenExistingMissingOrBlankViewId_whenDeleteView_thenCompletesOrEmitsExpectedError() {
        Mockito.doReturn(Mono.just(true)).when(savedViewRepository).deleteById(VIEW_ID);
        Mockito.doReturn(Mono.just(false)).when(savedViewRepository).deleteById("missing-id");

        StepVerifier.create(viewService.deleteView("  active-sessions-12345678  ")).verifyComplete();

        StepVerifier.create(viewService.deleteView("missing-id"))
                .expectError(SavedViewNotFoundException.class)
                .verify();

        StepVerifier.create(viewService.deleteView(StringUtils.EMPTY))
                .expectError(IllegalArgumentException.class)
                .verify();
    }

    @Test
    void givenUnknownInstanceOrViewLimitReached_whenCreateView_thenEmitsExpectedError() {
        CreateSavedViewCommand command = new CreateSavedViewCommand(
                VIEW_NAME,
                INSTANCE_ID,
                DATABASE_INDEX,
                "session:*",
                null,
                RedisDataType.STRING,
                List.of("key"));

        Mockito.doThrow(new InstanceNotFoundException(INSTANCE_ID))
                .when(instanceService)
                .resolveTarget(INSTANCE_ID, DATABASE_INDEX);

        StepVerifier.create(viewService.createView(command))
                .expectError(InstanceNotFoundException.class)
                .verify();

        ConnectionTarget resolvedTarget =
                new ConnectionTarget("Local Redis", "localhost", 6379, null, StringUtils.EMPTY, DATABASE_INDEX, false);
        Mockito.doReturn(resolvedTarget)
                .when(instanceService)
                .resolveTarget(INSTANCE_ID, DATABASE_INDEX);
        Mockito.doReturn(Mono.just(false))
                .when(savedViewRepository)
                .saveIfUnderLimit(Mockito.any(SavedView.class), Mockito.eq(ViewServiceImpl.MAX_SAVED_VIEWS));

        StepVerifier.create(viewService.createView(command))
                .expectErrorSatisfies(ex -> Assertions.assertThat(ex)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("Maximum limit"))
                .verify();
    }
}
