package io.github.mcakardev.rediboard.client;

import io.lettuce.core.api.StatefulRedisConnection;
import java.util.concurrent.CompletableFuture;

public record LettuceConnection(StatefulRedisConnection<String, String> connection)
        implements AutoCloseable {

    public boolean isOpen() {
        return connection.isOpen();
    }

    public CompletableFuture<Void> closeAsync() {
        return connection.closeAsync();
    }

    @Override
    public void close() {
        connection.close();
    }
}
