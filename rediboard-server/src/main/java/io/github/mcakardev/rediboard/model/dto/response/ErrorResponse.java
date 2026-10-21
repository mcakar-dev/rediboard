package io.github.mcakardev.rediboard.model.dto.response;

import java.time.Instant;

public record ErrorResponse(
        String error,
        String message,
        Instant timestamp,
        String path) {}
