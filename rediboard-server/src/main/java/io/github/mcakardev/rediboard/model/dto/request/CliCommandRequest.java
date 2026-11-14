package io.github.mcakardev.rediboard.model.dto.request;

public record CliCommandRequest(
        String command,
        Boolean acknowledgeWarning) {
}
