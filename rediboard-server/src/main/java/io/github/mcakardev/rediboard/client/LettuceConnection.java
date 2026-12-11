package io.github.mcakardev.rediboard.client;

import io.lettuce.core.api.StatefulRedisConnection;

public record LettuceConnection(StatefulRedisConnection<String, String> connection)
        implements AutoCloseable {

    public boolean isOpen() {
        return connection.isOpen();
    }

    @Override
    public void close() {
        connection.close();
    }
}
