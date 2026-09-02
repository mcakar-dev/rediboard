package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import lombok.Builder;

@Builder
public record RedisInstance(
        String id,
        String name,
        String host,
        int port,
        boolean ssl,
        boolean readOnly,
        RedisMode mode,
        ConnectionStatus status) {}
