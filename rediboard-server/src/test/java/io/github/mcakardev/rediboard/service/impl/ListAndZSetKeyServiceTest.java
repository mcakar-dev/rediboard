package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisListClient;
import io.github.mcakardev.rediboard.client.ReactiveRedisZSetClient;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ListElementRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementSetCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementsPushCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberWriteCommand;
import io.github.mcakardev.rediboard.model.enums.ListPushPosition;
import io.github.mcakardev.rediboard.service.InstanceService;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class ListAndZSetKeyServiceTest {

    private static final String INSTANCE_ID = "localhost-6379-0";
    private static final int DATABASE_INDEX = 0;
    private static final int DEFAULT_PORT = 6379;
    private static final ConnectionTarget WRITABLE_TARGET =
            new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);

    @Mock
    private InstanceService instanceService;

    @Mock
    private ReactiveRedisListClient listClient;

    @Mock
    private ReactiveRedisZSetClient zSetClient;

    @InjectMocks
    private ListKeyServiceImpl listKeyService;

    @InjectMocks
    private ZSetKeyServiceImpl zSetKeyService;

    @Test
    void givenValidListCommands_whenPushSetAndRemoveElements_thenResolvesWritableTargetAndDelegatesToClient() {
        ListElementsPushCommand pushCmd =
                new ListElementsPushCommand("jobs:pending", ListPushPosition.HEAD, List.of("job-1"));
        ListElementSetCommand setCmd = new ListElementSetCommand("jobs:pending", 0L, "job-updated");
        ListElementRemoveCommand removeCmd = new ListElementRemoveCommand("jobs:pending", "job-1", 1L);
        CollectionMutationResult mockResult = new CollectionMutationResult("jobs:pending", 1L);
        CollectionMutationResult expectedResult = new CollectionMutationResult("jobs:pending", 1L);

        Mockito.doReturn(WRITABLE_TARGET)
                .when(instanceService)
                .resolveWritableTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(mockResult))
                .when(listClient)
                .pushElements(Mockito.any(ConnectionTarget.class), Mockito.any(ListElementsPushCommand.class));
        Mockito.doReturn(Mono.just(mockResult))
                .when(listClient)
                .setElementAtIndex(Mockito.any(ConnectionTarget.class), Mockito.any(ListElementSetCommand.class));
        Mockito.doReturn(Mono.just(mockResult))
                .when(listClient)
                .removeElements(Mockito.any(ConnectionTarget.class), Mockito.any(ListElementRemoveCommand.class));

        StepVerifier.create(listKeyService.pushElements(INSTANCE_ID, DATABASE_INDEX, pushCmd))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();
        StepVerifier.create(listKeyService.setElementAtIndex(INSTANCE_ID, DATABASE_INDEX, setCmd))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();
        StepVerifier.create(listKeyService.removeElements(INSTANCE_ID, DATABASE_INDEX, removeCmd))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();

        Assertions.assertThatThrownBy(() -> listKeyService.pushElements(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
        Assertions.assertThatThrownBy(() -> listKeyService.setElementAtIndex(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
        Assertions.assertThatThrownBy(() -> listKeyService.removeElements(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void givenValidZSetCommands_whenUpsertAndRemoveMember_thenResolvesWritableTargetAndDelegatesToClient() {
        ZSetMemberWriteCommand upsertCmd = new ZSetMemberWriteCommand("leaderboard", "alice", 100.0);
        ZSetMemberRemoveCommand removeCmd = new ZSetMemberRemoveCommand("leaderboard", "alice");
        CollectionMutationResult mockResult = new CollectionMutationResult("leaderboard", 1L);
        CollectionMutationResult expectedResult = new CollectionMutationResult("leaderboard", 1L);

        Mockito.doReturn(WRITABLE_TARGET)
                .when(instanceService)
                .resolveWritableTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(mockResult))
                .when(zSetClient)
                .upsertMember(Mockito.any(ConnectionTarget.class), Mockito.any(ZSetMemberWriteCommand.class));
        Mockito.doReturn(Mono.just(mockResult))
                .when(zSetClient)
                .removeMember(Mockito.any(ConnectionTarget.class), Mockito.any(ZSetMemberRemoveCommand.class));

        StepVerifier.create(zSetKeyService.upsertMember(INSTANCE_ID, DATABASE_INDEX, upsertCmd))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();
        StepVerifier.create(zSetKeyService.removeMember(INSTANCE_ID, DATABASE_INDEX, removeCmd))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();

        Assertions.assertThatThrownBy(() -> zSetKeyService.upsertMember(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
        Assertions.assertThatThrownBy(() -> zSetKeyService.removeMember(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
    }
}
