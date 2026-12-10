package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CliCommandCatalog;
import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import io.github.mcakardev.rediboard.service.support.CliCommandSafetyGuard;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.protocol.CommandArgs;
import io.lettuce.core.protocol.ProtocolKeyword;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisCliClient implements ReactiveRedisCliClient {

    private static final String TARGET_NULL_MESSAGE = "target must not be null";
    private static final String COMMAND_NULL_MESSAGE = "command must not be null";
    private static final String SERVER_KEY_FORMAT = "%s:%d";
    private static final Duration METADATA_CACHE_TTL = Duration.ofHours(1);
    private static final String FLAG_READONLY = "readonly";
    private static final String FLAG_WRITE = "write";
    private static final String FLAG_ADMIN = "admin";
    private static final String FLAG_DENYOOM = "denyoom";
    private static final Set<String> ALWAYS_READONLY_DIAGNOSTIC_COMMANDS =
            Set.of("PING", "ECHO", "INFO", "TIME", "ROLE", "LASTSAVE");
    private static final int COMMAND_NAME_INDEX = 0;
    private static final int COMMAND_FLAGS_INDEX = 2;
    private static final int COMMAND_SUBCOMMANDS_INDEX = 9;
    private static final int MIN_COMMAND_SPEC_LENGTH = 3;
    private static final char REDIS_SUBCOMMAND_SEPARATOR = '|';
    private static final char SUBCOMMAND_SEPARATOR = ' ';

    private final RedisConnectionManager connectionManager;
    private final ConcurrentMap<String, Mono<Set<String>>> readOnlyCommandCache = new ConcurrentHashMap<>();

    @Override
    public Mono<CliCommandCatalog> getReadOnlyCommands(ConnectionTarget target) {
        Objects.requireNonNull(target, TARGET_NULL_MESSAGE);
        String serverKey = SERVER_KEY_FORMAT.formatted(target.host(), target.port());
        return readOnlyCommandCache
                .computeIfAbsent(serverKey, id -> createReadOnlyCommandsMono(target))
                .map(commands -> new CliCommandCatalog(commands, false))
                .onErrorResume(RuntimeException.class, ex -> {
                    log.warn(
                            "Failed to inspect Redis COMMAND metadata for {}, falling back to degraded baseline read-only set: {}",
                            serverKey,
                            ex.getMessage());
                    return Mono.just(new CliCommandCatalog(
                            CliCommandSafetyGuard.BASELINE_READONLY_COMMANDS,
                            true));
                });
    }

    @Override
    public Mono<CliResultValue> executeCommand(ConnectionTarget target, ParsedCliCommand command) {
        Objects.requireNonNull(target, TARGET_NULL_MESSAGE);
        Objects.requireNonNull(command, COMMAND_NULL_MESSAGE);
        return connectionManager.getCliConnection(target)
                .flatMap(commands -> dispatchCommand(commands, command));
    }

    private Mono<Set<String>> createReadOnlyCommandsMono(ConnectionTarget target) {
        return Mono.defer(() -> connectionManager
                        .getCliConnection(target)
                        .flatMapMany(RedisReactiveCommands::command)
                        .collectList()
                        .map(LettuceReactiveRedisCliClient::extractReadOnlyCommandNames))
                .cache(val -> METADATA_CACHE_TTL, err -> Duration.ZERO, () -> METADATA_CACHE_TTL);
    }

    private static Mono<CliResultValue> dispatchCommand(
            RedisReactiveCommands<String, String> commands, ParsedCliCommand command) {
        ProtocolKeyword keyword = createKeyword(command.commandName());
        CommandArgs<String, String> args = new CommandArgs<>(StringCodec.UTF8);
        for (String arg : command.arguments()) {
            args.add(arg);
        }
        return commands.<CliResultValue>dispatch(keyword, new RespCliCommandOutput(), args)
                .next()
                .defaultIfEmpty(CliResultValue.ofNil())
                .onErrorResume(
                        RedisCommandExecutionException.class,
                        ex -> Mono.just(CliResultValue.ofError(ex.getMessage())));
    }

    static ProtocolKeyword createKeyword(String commandName) {
        String upper = commandName.toUpperCase(Locale.ROOT);
        byte[] bytes = upper.getBytes(StandardCharsets.US_ASCII);
        return new ProtocolKeyword() {
            @Override
            public byte[] getBytes() {
                return bytes;
            }

            @Override
            public String toString() {
                return upper;
            }
        };
    }

    static Set<String> extractReadOnlyCommandNames(List<Object> rawEntries) {
        Set<String> readOnlyCommands = new HashSet<>(CliCommandSafetyGuard.BASELINE_READONLY_COMMANDS);
        for (Object entry : rawEntries) {
            if (entry instanceof List<?> spec) {
                applyCommandSpec(spec, readOnlyCommands);
            }
        }
        return Set.copyOf(readOnlyCommands);
    }

    private static void applyCommandSpec(List<?> spec, Set<String> readOnlyCommands) {
        updateSpecFlags(spec, readOnlyCommands);
        if (spec.size() > COMMAND_SUBCOMMANDS_INDEX
                && spec.get(COMMAND_SUBCOMMANDS_INDEX) instanceof List<?> subSpecs) {
            for (Object subEntry : subSpecs) {
                if (subEntry instanceof List<?> subSpec) {
                    updateSpecFlags(subSpec, readOnlyCommands);
                }
            }
        }
    }

    private static void updateSpecFlags(List<?> spec, Set<String> readOnlyCommands) {
        if (spec.size() < MIN_COMMAND_SPEC_LENGTH) {
            return;
        }
        if (spec.get(COMMAND_NAME_INDEX) instanceof String name
                && spec.get(COMMAND_FLAGS_INDEX) instanceof List<?> flags) {
            String normalizedName = name
                    .replace(REDIS_SUBCOMMAND_SEPARATOR, SUBCOMMAND_SEPARATOR)
                    .toUpperCase(Locale.ROOT);
            if (CliCommandSafetyGuard.CONTAINER_COMMANDS.contains(normalizedName)) {
                return;
            }
            if (isStrictlyReadOnlyFlags(flags)) {
                readOnlyCommands.add(normalizedName);
            } else if (!ALWAYS_READONLY_DIAGNOSTIC_COMMANDS.contains(normalizedName)
                    || hasMutatingOrAdminFlags(flags)) {
                readOnlyCommands.remove(normalizedName);
            }
        }
    }

    private static boolean hasMutatingOrAdminFlags(List<?> flags) {
        for (Object flagObj : flags) {
            String flag = String.valueOf(flagObj).toLowerCase(Locale.ROOT);
            if (FLAG_WRITE.equals(flag) || FLAG_ADMIN.equals(flag) || FLAG_DENYOOM.equals(flag)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStrictlyReadOnlyFlags(List<?> flags) {
        boolean hasReadOnly = false;
        for (Object flagObj : flags) {
            String flag = String.valueOf(flagObj).toLowerCase(Locale.ROOT);
            if (FLAG_WRITE.equals(flag) || FLAG_ADMIN.equals(flag) || FLAG_DENYOOM.equals(flag)) {
                return false;
            }
            if (FLAG_READONLY.equals(flag)) {
                hasReadOnly = true;
            }
        }
        return hasReadOnly;
    }
}
