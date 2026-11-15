package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CliCommandCatalog;
import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import reactor.core.publisher.Mono;

public interface ReactiveRedisCliClient {

    Mono<CliCommandCatalog> getReadOnlyCommands(ConnectionTarget target);

    Mono<CliResultValue> executeCommand(ConnectionTarget target, ParsedCliCommand command);
}
