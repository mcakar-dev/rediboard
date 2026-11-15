package io.github.mcakardev.rediboard.model.domain;

import lombok.Builder;

@Builder
public record CliExecutionResult(
        String command,
        long executionTimeMs,
        CliResultValue result,
        boolean metadataDegraded) {
}
