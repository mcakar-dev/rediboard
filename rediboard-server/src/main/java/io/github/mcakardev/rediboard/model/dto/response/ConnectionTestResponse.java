package io.github.mcakardev.rediboard.model.dto.response;

import io.github.mcakardev.rediboard.model.enums.RedisMode;

public record ConnectionTestResponse(
        boolean success,
        long latencyMs,
        String version,
        RedisMode mode,
        int databases) {}
