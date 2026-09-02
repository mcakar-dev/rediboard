package io.github.mcakardev.rediboard.client;

import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;

public record LettuceConnection(RedisClient client, StatefulRedisConnection<String, String> connection)
        implements AutoCloseable {

    @Override
    public void close() {
        connection.close();
        client.shutdown();
    }
}
