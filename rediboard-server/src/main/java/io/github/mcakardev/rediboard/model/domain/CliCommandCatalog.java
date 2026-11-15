package io.github.mcakardev.rediboard.model.domain;

import java.util.Set;

public record CliCommandCatalog(
        Set<String> readOnlyCommands,
        boolean degraded) {

    public CliCommandCatalog {
        readOnlyCommands = readOnlyCommands == null ? Set.of() : Set.copyOf(readOnlyCommands);
    }
}
