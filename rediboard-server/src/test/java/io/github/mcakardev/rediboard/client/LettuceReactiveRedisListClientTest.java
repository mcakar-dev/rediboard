package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.ListElementRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementSetCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementsPushCommand;
import io.github.mcakardev.rediboard.model.domain.RedisListKeyDetail;
import io.github.mcakardev.rediboard.model.enums.ListPushPosition;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import io.lettuce.core.output.CommandOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.CommandType;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class LettuceReactiveRedisListClientTest {

    private static final int DEFAULT_PORT = 6379;
    private static final ConnectionTarget TARGET =
            new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);
    private static final String LIST_KEY = "jobs:pending";

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    @Test
    @SuppressWarnings("unchecked")
    void givenListWithMoreOrNoMoreItems_whenGetListKey_thenReturnsListKeyDetailWithComputedHasMore() {
        LettuceReactiveRedisListClient client = new LettuceReactiveRedisListClient(connectionManager);
        KeyDetailQuery firstPageQuery =
                KeyDetailQuery.of(LIST_KEY, false, KeyDetailQuery.INITIAL_CURSOR, 2, "*", 0L, 2);
        KeyDetailQuery lastPageQuery =
                KeyDetailQuery.of(LIST_KEY, false, KeyDetailQuery.INITIAL_CURSOR, 2, "*", 2L, 2);

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(-1L)).when(reactiveCommands).pttl(LIST_KEY);
        Mockito.doReturn(Mono.just(3L)).when(reactiveCommands).llen(LIST_KEY);
        Mockito.doReturn(Flux.just(256L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doReturn(Flux.just("job-1", "job-2")).when(reactiveCommands).lrange(LIST_KEY, 0L, 1L);
        Mockito.doReturn(Flux.just("job-3")).when(reactiveCommands).lrange(LIST_KEY, 2L, 3L);

        RedisListKeyDetail expectedFirstPage = new RedisListKeyDetail(
                LIST_KEY, "list", -1L, 3L, 256L, 0L, 2, true, List.of("job-1", "job-2"));
        RedisListKeyDetail expectedLastPage = new RedisListKeyDetail(
                LIST_KEY, "list", -1L, 3L, 256L, 2L, 2, false, List.of("job-3"));

        StepVerifier.create(client.getListKey(TARGET, firstPageQuery))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedFirstPage))
                .verifyComplete();
        StepVerifier.create(client.getListKey(TARGET, lastPageQuery))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedLastPage))
                .verifyComplete();

        Mockito.verify(reactiveCommands, Mockito.never()).type(Mockito.anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenLargeListElements_whenGetListKey_thenTruncatesAtByteBudgetAndRejectsOversizeSingleItem() {
        LettuceReactiveRedisListClient client = new LettuceReactiveRedisListClient(connectionManager);
        KeyDetailQuery query =
                KeyDetailQuery.of(LIST_KEY, false, KeyDetailQuery.INITIAL_CURSOR, 10, "*", 0L, 10);
        String threeMbItem = "x".repeat(3_000_000);
        String twoMbItem = "y".repeat(2_000_000);
        String elevenMbItem = "z".repeat((int) RedisKeyMetadataHelper.MAX_SINGLE_PAGE_HARD_BYTES + 1);

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(-1L)).when(reactiveCommands).pttl(LIST_KEY);
        Mockito.doReturn(Mono.just(2L)).when(reactiveCommands).llen(LIST_KEY);
        Mockito.doReturn(Flux.just(256L))
                .when(reactiveCommands)
                .dispatch(Mockito.eq(CommandType.MEMORY), Mockito.any(CommandOutput.class), Mockito.any(CommandArgs.class));
        Mockito.doReturn(Flux.just(threeMbItem, twoMbItem), Flux.just(elevenMbItem))
                .when(reactiveCommands)
                .lrange(LIST_KEY, 0L, 9L);

        StepVerifier.create(client.getListKey(TARGET, query))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.value()).hasSize(1);
                    Assertions.assertThat(actual.hasMore()).isTrue();
                })
                .verifyComplete();

        StepVerifier.create(client.getListKey(TARGET, query))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("exceeds maximum loadable limit"))
                .verify();
    }

    @Test
    void givenValidOrInvalidInputs_whenPushSetAndRemoveElements_thenExecutesCommandsOrMapsErrors() {
        LettuceReactiveRedisListClient client = new LettuceReactiveRedisListClient(connectionManager);
        ListElementsPushCommand headPush =
                new ListElementsPushCommand(LIST_KEY, ListPushPosition.HEAD, List.of("job-a", "job-b"));
        ListElementsPushCommand tailPush =
                new ListElementsPushCommand(LIST_KEY, ListPushPosition.TAIL, List.of("job-c"));
        ListElementSetCommand setCmd = new ListElementSetCommand(LIST_KEY, 0L, "job-updated");
        ListElementSetCommand outOfRangeSetCmd = new ListElementSetCommand(LIST_KEY, 99L, "job-updated");
        ListElementRemoveCommand removeCmd = new ListElementRemoveCommand(LIST_KEY, "job-a", 1L);

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("list")).when(reactiveCommands).type(LIST_KEY);
        Mockito.doReturn(Mono.just(2L)).when(reactiveCommands).lpush(LIST_KEY, "job-a", "job-b");
        Mockito.doReturn(Mono.just(3L)).when(reactiveCommands).rpush(LIST_KEY, "job-c");
        Mockito.doReturn(Mono.just("OK")).when(reactiveCommands).lset(LIST_KEY, 0L, "job-updated");
        Mockito.doReturn(Mono.error(new RedisCommandExecutionException("ERR index out of range")))
                .when(reactiveCommands)
                .lset(LIST_KEY, 99L, "job-updated");
        Mockito.doReturn(Mono.just(1L)).when(reactiveCommands).lrem(LIST_KEY, 1L, "job-a");

        StepVerifier.create(client.pushElements(TARGET, headPush))
                .expectNext(new CollectionMutationResult(LIST_KEY, 2L))
                .verifyComplete();
        StepVerifier.create(client.pushElements(TARGET, tailPush))
                .expectNext(new CollectionMutationResult(LIST_KEY, 1L))
                .verifyComplete();
        StepVerifier.create(client.setElementAtIndex(TARGET, setCmd))
                .expectNext(new CollectionMutationResult(LIST_KEY, 1L))
                .verifyComplete();
        StepVerifier.create(client.setElementAtIndex(TARGET, outOfRangeSetCmd))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("List index 99 is out of range"))
                .verify();
        StepVerifier.create(client.removeElements(TARGET, removeCmd))
                .expectNext(new CollectionMutationResult(LIST_KEY, 1L))
                .verifyComplete();

        Mockito.doReturn(Mono.just("hash")).when(reactiveCommands).type(LIST_KEY);
        StepVerifier.create(client.pushElements(TARGET, headPush))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("only 'list' keys are supported"))
                .verify();

        Mockito.doReturn(Mono.just("list")).when(reactiveCommands).type(LIST_KEY);
        Mockito.doReturn(Mono.error(new RedisCommandExecutionException("OOM command not allowed")))
                .when(reactiveCommands)
                .lset(LIST_KEY, 0L, "job-updated");
        StepVerifier.create(client.setElementAtIndex(TARGET, setCmd))
                .expectError(RedisCommandExecutionException.class)
                .verify();

        Mockito.doReturn(Mono.error(new IllegalStateException("unexpected state")))
                .when(reactiveCommands)
                .lset(LIST_KEY, 0L, "job-updated");
        StepVerifier.create(client.setElementAtIndex(TARGET, setCmd))
                .expectError(IllegalStateException.class)
                .verify();

        Mockito.doReturn(Mono.just("none")).when(reactiveCommands).type(LIST_KEY);
        StepVerifier.create(client.removeElements(TARGET, removeCmd))
                .expectError(KeyNotFoundException.class)
                .verify();
    }
}
