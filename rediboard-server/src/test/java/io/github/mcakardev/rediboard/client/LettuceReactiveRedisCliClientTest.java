package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import io.github.mcakardev.rediboard.util.CliCommandTokenizer;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import io.lettuce.core.output.CommandOutput;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.ProtocolKeyword;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class LettuceReactiveRedisCliClientTest {

    private static final ConnectionTarget TARGET =
            new ConnectionTarget("Local Redis", "localhost", 6379, "", "", 0, false);

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> commands;

    @InjectMocks
    private LettuceReactiveRedisCliClient cliClient;

    @Test
    void givenRespCliCommandOutputSignals_whenDecoded_thenBuildsExpectedCliResultValueHierarchy() {
        RespCliCommandOutput stringOut = new RespCliCommandOutput();
        stringOut.set(ByteBuffer.wrap("hello".getBytes(StandardCharsets.UTF_8)));
        Assertions.assertThat(stringOut.get()).isEqualTo(CliResultValue.ofString("hello"));

        RespCliCommandOutput nilOut = new RespCliCommandOutput();
        nilOut.set(null);
        Assertions.assertThat(nilOut.get()).isEqualTo(CliResultValue.ofNil());

        RespCliCommandOutput statusOut = new RespCliCommandOutput();
        statusOut.setSingle(ByteBuffer.wrap("OK".getBytes(StandardCharsets.UTF_8)));
        Assertions.assertThat(statusOut.get()).isEqualTo(CliResultValue.ofStatus("OK"));

        RespCliCommandOutput nilStatusOut = new RespCliCommandOutput();
        nilStatusOut.setSingle(null);
        Assertions.assertThat(nilStatusOut.get()).isEqualTo(CliResultValue.ofNil());

        RespCliCommandOutput intOut = new RespCliCommandOutput();
        intOut.set(42L);
        Assertions.assertThat(intOut.get()).isEqualTo(CliResultValue.ofInteger(42L));

        RespCliCommandOutput doubleOut = new RespCliCommandOutput();
        doubleOut.set(3.14);
        Assertions.assertThat(doubleOut.get()).isEqualTo(CliResultValue.ofDouble(3.14));

        RespCliCommandOutput nilMultiOut = new RespCliCommandOutput();
        nilMultiOut.multi(-1);
        nilMultiOut.complete(0);
        Assertions.assertThat(nilMultiOut.get()).isEqualTo(CliResultValue.ofNil());

        RespCliCommandOutput nestedMultiOut = new RespCliCommandOutput();
        nestedMultiOut.multi(2);
        nestedMultiOut.multi(1);
        nestedMultiOut.set(ByteBuffer.wrap("nested".getBytes(StandardCharsets.UTF_8)));
        nestedMultiOut.complete(2);
        nestedMultiOut.complete(1);
        nestedMultiOut.set(99L);
        nestedMultiOut.complete(1);
        nestedMultiOut.complete(0);

        Assertions.assertThat(nestedMultiOut.get())
                .isEqualTo(CliResultValue.ofArray(List.of(
                        CliResultValue.ofArray(List.of(CliResultValue.ofString("nested"))),
                        CliResultValue.ofInteger(99L))));

        RespCliCommandOutput truncatedMultiOut = new RespCliCommandOutput();
        truncatedMultiOut.multi(RespCliCommandOutput.MAX_ARRAY_ELEMENTS + 5);
        for (int i = 0; i < RespCliCommandOutput.MAX_ARRAY_ELEMENTS + 5; i++) {
            truncatedMultiOut.set((long) i);
        }
        truncatedMultiOut.complete(0);
        List<?> truncatedElements = ((CliResultValue.CliArray) truncatedMultiOut.get()).elements();
        Assertions.assertThat(truncatedElements)
                .hasSize(RespCliCommandOutput.MAX_ARRAY_ELEMENTS + 1);
    }

    @Test
    void givenCommandMetadataAndErrorFallback_whenGetReadOnlyCommands_thenCachesAndExtractsReadOnlySet() {
        List<Object> commandSpecs = List.of(
                List.of("customro", 1, List.of("readonly", "fast")),
                List.of("get", 2, List.of("readonly", "write")),
                List.of("admincmd", 1, List.of("readonly", "admin")),
                List.of("oomcmd", 1, List.of("readonly", "denyoom")),
                List.of("noroflag", 1, List.of("fast")),
                List.of("short"),
                List.of(123, 1, "not-a-list"),
                List.of("validname", 1, "not-a-list"),
                "not-a-list");

        Mockito.doReturn(Mono.just(commands)).when(connectionManager).getCliConnection(TARGET);
        Mockito.doReturn(Flux.fromIterable(commandSpecs)).when(commands).command();

        StepVerifier.create(cliClient.getReadOnlyCommands(TARGET))
                .assertNext(catalog -> {
                    Assertions.assertThat(catalog.degraded()).isFalse();
                    Assertions.assertThat(catalog.readOnlyCommands()).contains("CUSTOMRO");
                    Assertions.assertThat(catalog.readOnlyCommands()).doesNotContain("GET");
                })
                .verifyComplete();

        ConnectionTarget failingTarget =
                new ConnectionTarget("Failing Redis", "localhost", 6380, "", "", 0, false);
        Mockito.doReturn(Mono.error(new IllegalStateException("COMMAND disabled")))
                .when(connectionManager)
                .getCliConnection(failingTarget);

        StepVerifier.create(cliClient.getReadOnlyCommands(failingTarget))
                .assertNext(catalog -> {
                    Assertions.assertThat(catalog.degraded()).isTrue();
                    Assertions.assertThat(catalog.readOnlyCommands()).contains("GET", "SCAN");
                })
                .verifyComplete();

        ConnectionTarget aliceTarget =
                new ConnectionTarget("Alice Redis", "localhost", 6379, "alice", "pw", 0, false);
        ConnectionTarget bobTarget =
                new ConnectionTarget("Bob Redis", "localhost", 6379, "bob", "pw", 0, false);
        Mockito.doReturn(Mono.just(commands)).when(connectionManager).getCliConnection(aliceTarget);
        Mockito.doReturn(Mono.just(commands)).when(connectionManager).getCliConnection(bobTarget);

        StepVerifier.create(cliClient.getReadOnlyCommands(aliceTarget))
                .assertNext(catalog -> Assertions.assertThat(catalog.degraded()).isFalse())
                .verifyComplete();
        StepVerifier.create(cliClient.getReadOnlyCommands(bobTarget))
                .assertNext(catalog -> Assertions.assertThat(catalog.degraded()).isFalse())
                .verifyComplete();

        Mockito.verify(connectionManager).getCliConnection(aliceTarget);
        Mockito.verify(connectionManager).getCliConnection(bobTarget);
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenParsedCliCommand_whenExecuteCommand_thenDispatchesAndHandlesErrors() {
        Mockito.doReturn(Mono.just(commands)).when(connectionManager).getCliConnection(TARGET);
        Mockito.doReturn(
                        Flux.just(CliResultValue.ofString("bar")),
                        Flux.empty(),
                        Flux.error(new RedisCommandExecutionException("ERR syntax error")))
                .when(commands)
                .dispatch(
                        Mockito.any(ProtocolKeyword.class),
                        Mockito.any(CommandOutput.class),
                        Mockito.any(CommandArgs.class));

        ParsedCliCommand getCommand = CliCommandTokenizer.parse("GET foo", false);

        StepVerifier.create(cliClient.executeCommand(TARGET, getCommand))
                .expectNext(CliResultValue.ofString("bar"))
                .verifyComplete();

        StepVerifier.create(cliClient.executeCommand(TARGET, getCommand))
                .expectNext(CliResultValue.ofNil())
                .verifyComplete();

        StepVerifier.create(cliClient.executeCommand(TARGET, getCommand))
                .expectNext(CliResultValue.ofError("ERR syntax error"))
                .verifyComplete();

        ProtocolKeyword keyword = LettuceReactiveRedisCliClient.createKeyword("get");
        Assertions.assertThat(keyword).hasToString("GET");
        Assertions.assertThat(new String(keyword.getBytes(), StandardCharsets.US_ASCII)).isEqualTo("GET");
    }

    @Test
    void givenRedis7SubcommandSpecs_whenExtractReadOnlyCommandNames_thenParsesSubcommandsAndIgnoresContainers() {
        List<Object> memorySubcommands = List.of(
                List.of("memory|usage", -3, List.of("readonly")),
                List.of("memory|purge", -2, List.of("admin")),
                "non-list-subentry");
        List<Object> memorySpec = List.of(
                "memory", 2, List.of("readonly"), 0, 0, 0, List.of(), List.of(), List.of(), memorySubcommands);
        List<Object> pingSpec = List.of("ping", -1, List.of("fast"));
        List<Object> infoWriteSpec = List.of("info", -1, List.of("write"));
        List<Object> nonListSubSpec = List.of(
                "custominfo", 1, List.of("readonly"), 0, 0, 0, List.of(), List.of(), List.of(), "not-a-list");
        List<Object> shortSpec = List.of("short", 1);
        List<Object> nonStringNameSpec = List.of(123, 1, List.of("readonly"));

        Set<String> result = LettuceReactiveRedisCliClient.extractReadOnlyCommandNames(
                List.of("non-list-entry", shortSpec, nonStringNameSpec, memorySpec, pingSpec, infoWriteSpec, nonListSubSpec));

        Assertions.assertThat(result)
                .contains("MEMORY USAGE", "CUSTOMINFO", "PING")
                .doesNotContain("MEMORY", "MEMORY PURGE", "INFO");
    }
}
