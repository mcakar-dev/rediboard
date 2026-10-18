package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;

public interface RedisClientFactory {

    LettuceConnection connect(ConnectionTarget target);
}
