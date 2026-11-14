package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.enums.RedisInfoSection;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisMonitorClient implements ReactiveRedisMonitorClient {

    private static final String TARGET_NULL_MESSAGE = "target must not be null";

    private final RedisConnectionManager connectionManager;

    @Override
    public Mono<String> fetchInfo(ConnectionTarget target, RedisInfoSection section) {
        Objects.requireNonNull(target, TARGET_NULL_MESSAGE);
        RedisInfoSection resolvedSection = section == null ? RedisInfoSection.ALL : section;
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> executeInfoCommand(commands, resolvedSection))
                .defaultIfEmpty(StringUtils.EMPTY);
    }

    private static Mono<String> executeInfoCommand(
            RedisReactiveCommands<String, String> commands, RedisInfoSection section) {
        if (RedisInfoSection.ALL == section) {
            return commands.info();
        }
        return commands.info(section.getSectionName());
    }
}
