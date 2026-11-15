package io.github.mcakardev.rediboard.model.dto.response;

public record CliCommandResponse(
        String command,
        long executionTimeMs,
        CliResultResponse result,
        boolean metadataDegraded) {
}
