package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisHashClient;
import io.github.mcakardev.rediboard.client.ReactiveRedisSetClient;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.HashFieldDeleteCommand;
import io.github.mcakardev.rediboard.model.domain.HashFieldWriteCommand;
import io.github.mcakardev.rediboard.model.domain.SetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.SetMembersWriteCommand;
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
class HashAndSetKeyServiceTest {

    private static final String INSTANCE_ID = "localhost-6379-0";
    private static final int DATABASE_INDEX = 0;
    private static final int DEFAULT_PORT = 6379;
    private static final ConnectionTarget WRITABLE_TARGET =
            new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);

    @Mock
    private InstanceService instanceService;

    @Mock
    private ReactiveRedisHashClient hashClient;

    @Mock
    private ReactiveRedisSetClient setClient;

    @InjectMocks
    private HashKeyServiceImpl hashKeyService;

    @InjectMocks
    private SetKeyServiceImpl setKeyService;

    @Test
    void givenValidHashCommands_whenUpsertAndDeleteField_thenResolvesWritableTargetAndDelegatesToClient() {
        HashFieldWriteCommand writeCommand = new HashFieldWriteCommand("user:1:profile", "email", "a@b.com");
        HashFieldDeleteCommand deleteCommand = new HashFieldDeleteCommand("user:1:profile", "email");
        CollectionMutationResult mockResult = new CollectionMutationResult("user:1:profile", 1L);
        CollectionMutationResult expectedResult = new CollectionMutationResult("user:1:profile", 1L);

        Mockito.doReturn(WRITABLE_TARGET)
                .when(instanceService)
                .resolveWritableTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(mockResult))
                .when(hashClient)
                .upsertField(Mockito.any(ConnectionTarget.class), Mockito.any(HashFieldWriteCommand.class));
        Mockito.doReturn(Mono.just(mockResult))
                .when(hashClient)
                .deleteField(Mockito.any(ConnectionTarget.class), Mockito.any(HashFieldDeleteCommand.class));

        StepVerifier.create(hashKeyService.upsertField(INSTANCE_ID, DATABASE_INDEX, writeCommand))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();
        StepVerifier.create(hashKeyService.deleteField(INSTANCE_ID, DATABASE_INDEX, deleteCommand))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();

        Assertions.assertThatThrownBy(() -> hashKeyService.upsertField(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
        Assertions.assertThatThrownBy(() -> hashKeyService.deleteField(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void givenValidSetCommands_whenAddAndRemoveMember_thenResolvesWritableTargetAndDelegatesToClient() {
        SetMembersWriteCommand addCommand = new SetMembersWriteCommand("user:1:roles", List.of("ADMIN"));
        SetMemberRemoveCommand removeCommand = new SetMemberRemoveCommand("user:1:roles", "ADMIN");
        CollectionMutationResult mockResult = new CollectionMutationResult("user:1:roles", 1L);
        CollectionMutationResult expectedResult = new CollectionMutationResult("user:1:roles", 1L);

        Mockito.doReturn(WRITABLE_TARGET)
                .when(instanceService)
                .resolveWritableTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(mockResult))
                .when(setClient)
                .addMembers(Mockito.any(ConnectionTarget.class), Mockito.any(SetMembersWriteCommand.class));
        Mockito.doReturn(Mono.just(mockResult))
                .when(setClient)
                .removeMember(Mockito.any(ConnectionTarget.class), Mockito.any(SetMemberRemoveCommand.class));

        StepVerifier.create(setKeyService.addMembers(INSTANCE_ID, DATABASE_INDEX, addCommand))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();
        StepVerifier.create(setKeyService.removeMember(INSTANCE_ID, DATABASE_INDEX, removeCommand))
                .assertNext(actual -> Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedResult))
                .verifyComplete();

        Assertions.assertThatThrownBy(() -> setKeyService.addMembers(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
        Assertions.assertThatThrownBy(() -> setKeyService.removeMember(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
    }
}
