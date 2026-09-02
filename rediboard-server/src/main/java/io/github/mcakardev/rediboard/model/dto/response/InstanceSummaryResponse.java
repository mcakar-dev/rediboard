package io.github.mcakardev.rediboard.model.dto.response;

import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.RedisMode;

public record InstanceSummaryResponse(
        String id,
        String name,
        String host,
        int port,
        ConnectionStatus status,
        RedisMode mode,
        boolean readOnly) {}
