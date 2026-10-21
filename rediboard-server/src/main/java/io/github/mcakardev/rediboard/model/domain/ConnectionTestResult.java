package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.RedisMode;

public record ConnectionTestResult(
        boolean success,
        long latencyMs,
        String version,
        RedisMode mode,
        int databases) {}
