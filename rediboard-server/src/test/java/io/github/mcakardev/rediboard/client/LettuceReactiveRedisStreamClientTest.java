package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.exception.KeyNotFoundException;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisStreamKeyDetail;
import io.github.mcakardev.rediboard.model.domain.StreamEntry;
import io.github.mcakardev.rediboard.model.domain.StreamEntryCreatedResult;
import io.github.mcakardev.rediboard.model.domain.StreamEntryRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.StreamEntryWriteCommand;
import io.lettuce.core.Limit;
import io.lettuce.core.Range;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.StreamMessage;
import io.lettuce.core.XAddArgs;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import io.lettuce.core.output.CommandOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.CommandType;
import java.util.List;
import java.util.Map;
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
class LettuceReactiveRedisStreamClientTest {

    private static final int DEFAULT_PORT = 6379;
    private static final ConnectionTarget TARGET =
            new ConnectionTarget("Local Redis", "localhost", DEFAULT_PORT, null, StringUtils.EMPTY, 0, false);
    private static final String STREAM_KEY = "events:orders";

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> reactiveCommands;

    @Test
    @SuppressWarnings("unchecked")
    void givenStreamWithMoreOrNoMoreEntries_whenGetStreamKey_thenComputesLookaheadHasMoreAndNextId() {
        LettuceReactiveRedisStreamClient client = new LettuceReactiveRedisStreamClient(connectionManager);
        KeyDetailQuery firstPageQuery =
                KeyDetailQuery.of(STREAM_KEY, false, "0", 2, "*", 0L, 2, "-", "+");
        KeyDetailQuery secondPageQuery =
                KeyDetailQuery.of(STREAM_KEY, false, "0", 2, "*", 0L, 2, "1700000000003-0", "+");
        KeyDetailQuery invalidRangeQuery =
                KeyDetailQuery.of(STREAM_KEY, false, "0", 2, "*", 0L, 2, "bad-id", "+");

        StreamMessage<String, String> msg1 =
                new StreamMessage<>(STREAM_KEY, "1700000000001-0", Map.of("orderId", "1"));
        StreamMessage<String, String> msg2 =
                new StreamMessage<>(STREAM_KEY, "1700000000002-0", Map.of("orderId", "2"));
        StreamMessage<String, String> msg3 =
                new StreamMessage<>(STREAM_KEY, "1700000000003-0", Map.of("orderId", "3"));

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(-1L)).when(reactiveCommands).pttl(STREAM_KEY);
        Mockito.doReturn(Mono.just(3L)).when(reactiveCommands).xlen(STREAM_KEY);
        Mockito.doReturn(Flux.just(512L))
                .when(reactiveCommands)
                .dispatch(
                        Mockito.eq(CommandType.MEMORY),
                        Mockito.any(CommandOutput.class),
                        Mockito.any(CommandArgs.class));
        Mockito.doReturn(
                        Flux.just(msg1, msg2, msg3),
                        Flux.just(msg3),
                        Flux.error(new RedisCommandExecutionException("ERR Invalid stream ID")),
                        Flux.error(new RedisCommandExecutionException("NOPERM no permissions")))
                .when(reactiveCommands)
                .xrange(Mockito.eq(STREAM_KEY), Mockito.any(Range.class), Mockito.any(Limit.class));

        RedisStreamKeyDetail expectedFirstPage = new RedisStreamKeyDetail(
                STREAM_KEY,
                "stream",
                -1L,
                3L,
                512L,
                "-",
                "+",
                "1700000000003-0",
                true,
                List.of(
                        new StreamEntry("1700000000001-0", Map.of("orderId", "1")),
                        new StreamEntry("1700000000002-0", Map.of("orderId", "2"))));
        RedisStreamKeyDetail expectedSecondPage = new RedisStreamKeyDetail(
                STREAM_KEY,
                "stream",
                -1L,
                3L,
                512L,
                "1700000000003-0",
                "+",
                null,
                false,
                List.of(new StreamEntry("1700000000003-0", Map.of("orderId", "3"))));

        StepVerifier.create(client.getStreamKey(TARGET, firstPageQuery))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedFirstPage))
                .verifyComplete();
        StepVerifier.create(client.getStreamKey(TARGET, secondPageQuery))
                .assertNext(actual ->
                        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expectedSecondPage))
                .verifyComplete();
        StepVerifier.create(client.getStreamKey(TARGET, invalidRangeQuery))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("Invalid stream range 'bad-id' - '+'"))
                .verify();
        StepVerifier.create(client.getStreamKey(TARGET, firstPageQuery))
                .expectError(RedisCommandExecutionException.class)
                .verify();

        Mockito.verify(reactiveCommands, Mockito.never()).type(Mockito.anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenLargeStreamEntries_whenGetStreamKey_thenStopsAtByteBudgetWithNextIdAndRejectsOverHardLimit() {
        LettuceReactiveRedisStreamClient client = new LettuceReactiveRedisStreamClient(connectionManager);
        KeyDetailQuery query =
                KeyDetailQuery.of(STREAM_KEY, false, "0", 10, "*", 0L, 10, "-", "+");
        String threeMbPayload = "a".repeat(3_000_000);
        String twoMbPayload = "b".repeat(2_000_000);
        String elevenMbPayload = "c".repeat((int) RedisKeyMetadataHelper.MAX_SINGLE_PAGE_HARD_BYTES + 1);

        StreamMessage<String, String> largeMsg1 =
                new StreamMessage<>(STREAM_KEY, "1700000000010-0", Map.of("payload", threeMbPayload));
        StreamMessage<String, String> largeMsg2 =
                new StreamMessage<>(STREAM_KEY, "1700000000020-0", Map.of("payload", twoMbPayload));
        StreamMessage<String, String> hugeMsg =
                new StreamMessage<>(STREAM_KEY, "1700000000030-0", Map.of("payload", elevenMbPayload));

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(-1L)).when(reactiveCommands).pttl(STREAM_KEY);
        Mockito.doReturn(Mono.just(2L)).when(reactiveCommands).xlen(STREAM_KEY);
        Mockito.doReturn(Flux.just(512L))
                .when(reactiveCommands)
                .dispatch(
                        Mockito.eq(CommandType.MEMORY),
                        Mockito.any(CommandOutput.class),
                        Mockito.any(CommandArgs.class));
        Mockito.doReturn(Flux.just(largeMsg1, largeMsg2), Flux.just(hugeMsg))
                .when(reactiveCommands)
                .xrange(Mockito.eq(STREAM_KEY), Mockito.any(Range.class), Mockito.any(Limit.class));

        StepVerifier.create(client.getStreamKey(TARGET, query))
                .assertNext(actual -> {
                    Assertions.assertThat(actual.value()).hasSize(1);
                    Assertions.assertThat(actual.hasMore()).isTrue();
                    Assertions.assertThat(actual.nextId()).isEqualTo("1700000000020-0");
                })
                .verifyComplete();

        StepVerifier.create(client.getStreamKey(TARGET, query))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("exceeds maximum loadable limit"))
                .verify();
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenValidOrInvalidInputs_whenAddAndDeleteStreamEntries_thenExecutesCommandsOrMapsErrors() {
        LettuceReactiveRedisStreamClient client = new LettuceReactiveRedisStreamClient(connectionManager);
        StreamEntryWriteCommand autoIdWrite =
                new StreamEntryWriteCommand(STREAM_KEY, "*", Map.of("event", "created"));
        StreamEntryWriteCommand explicitIdWrite =
                new StreamEntryWriteCommand(STREAM_KEY, "1700000000005-0", Map.of("event", "paid"));
        StreamEntryWriteCommand invalidIdWrite =
                new StreamEntryWriteCommand(STREAM_KEY, "0-0", Map.of("event", "invalid"));
        StreamEntryRemoveCommand deleteCmd = new StreamEntryRemoveCommand(STREAM_KEY, "1700000000005-0");

        Mockito.doReturn(Mono.just(reactiveCommands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just("stream")).when(reactiveCommands).type(STREAM_KEY);
        Mockito.doReturn(Mono.just("1700000000001-0"))
                .when(reactiveCommands)
                .xadd(Mockito.eq(STREAM_KEY), Mockito.any(Map.class));
        Mockito.doReturn(
                        Mono.just("1700000000005-0"),
                        Mono.error(new RedisCommandExecutionException("ERR The ID specified in XADD must be greater than 0-0")),
                        Mono.error(new RedisCommandExecutionException("OOM command not allowed")))
                .when(reactiveCommands)
                .xadd(Mockito.eq(STREAM_KEY), Mockito.any(XAddArgs.class), Mockito.any(Map.class));
        Mockito.doReturn(Mono.just(1L)).when(reactiveCommands).xdel(STREAM_KEY, "1700000000005-0");

        StepVerifier.create(client.addEntry(TARGET, autoIdWrite))
                .expectNext(new StreamEntryCreatedResult(STREAM_KEY, "1700000000001-0"))
                .verifyComplete();
        StepVerifier.create(client.addEntry(TARGET, explicitIdWrite))
                .expectNext(new StreamEntryCreatedResult(STREAM_KEY, "1700000000005-0"))
                .verifyComplete();
        StepVerifier.create(client.addEntry(TARGET, invalidIdWrite))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("Invalid stream entry ID '0-0'"))
                .verify();
        StepVerifier.create(client.addEntry(TARGET, explicitIdWrite))
                .expectError(RedisCommandExecutionException.class)
                .verify();
        StepVerifier.create(client.deleteEntry(TARGET, deleteCmd))
                .expectNext(new CollectionMutationResult(STREAM_KEY, 1L))
                .verifyComplete();

        Mockito.doReturn(Mono.just("string")).when(reactiveCommands).type(STREAM_KEY);
        StepVerifier.create(client.addEntry(TARGET, autoIdWrite))
                .expectErrorSatisfies(error -> Assertions.assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("only 'stream' keys are supported"))
                .verify();

        Mockito.doReturn(Mono.just("none")).when(reactiveCommands).type(STREAM_KEY);
        StepVerifier.create(client.deleteEntry(TARGET, deleteCmd))
                .expectError(KeyNotFoundException.class)
                .verify();
    }
}
