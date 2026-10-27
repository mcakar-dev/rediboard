package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisStreamClient;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.StreamEntryCreatedResult;
import io.github.mcakardev.rediboard.model.domain.StreamEntryRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.StreamEntryWriteCommand;
import io.github.mcakardev.rediboard.service.InstanceService;
import java.util.Map;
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
class StreamKeyServiceTest {

    private static final String INSTANCE_ID = "localhost-6379-0";
    private static final int DATABASE_INDEX = 0;
    private static final int DEFAULT_PORT = 6379;
    private static final ConnectionTarget WRITABLE_TARGET =
            new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);

    @Mock
    private InstanceService instanceService;

    @Mock
    private ReactiveRedisStreamClient streamClient;

    @InjectMocks
    private StreamKeyServiceImpl streamKeyService;

    @Test
    void givenValidStreamCommands_whenAddAndDeleteEntry_thenResolvesWritableTargetAndDelegatesToClient() {
        StreamEntryWriteCommand addCmd =
                new StreamEntryWriteCommand("events:orders", "*", Map.of("event", "created"));
        StreamEntryRemoveCommand deleteCmd = new StreamEntryRemoveCommand("events:orders", "1700000000001-0");
        StreamEntryCreatedResult mockCreated =
                new StreamEntryCreatedResult("events:orders", "1700000000001-0");
        StreamEntryCreatedResult expectedCreated =
                new StreamEntryCreatedResult("events:orders", "1700000000001-0");
        CollectionMutationResult mockDeleted = new CollectionMutationResult("events:orders", 1L);
        CollectionMutationResult expectedDeleted = new CollectionMutationResult("events:orders", 1L);

        Mockito.doReturn(WRITABLE_TARGET)
                .when(instanceService)
                .resolveWritableTarget(Mockito.anyString(), Mockito.anyInt());
        Mockito.doReturn(Mono.just(mockCreated))
                .when(streamClient)
                .addEntry(Mockito.any(ConnectionTarget.class), Mockito.any(StreamEntryWriteCommand.class));
        Mockito.doReturn(Mono.just(mockDeleted))
                .when(streamClient)
                .deleteEntry(Mockito.any(ConnectionTarget.class), Mockito.any(StreamEntryRemoveCommand.class));

        StepVerifier.create(streamKeyService.addEntry(INSTANCE_ID, DATABASE_INDEX, addCmd))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedCreated))
                .verifyComplete();
        StepVerifier.create(streamKeyService.deleteEntry(INSTANCE_ID, DATABASE_INDEX, deleteCmd))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedDeleted))
                .verifyComplete();

        Assertions.assertThatThrownBy(() -> streamKeyService.addEntry(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
        Assertions.assertThatThrownBy(() -> streamKeyService.deleteEntry(INSTANCE_ID, DATABASE_INDEX, null))
                .isInstanceOf(NullPointerException.class);
    }
}
