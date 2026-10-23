package io.github.mcakardev.rediboard.model.domain;

import java.util.List;

public record KeyScanPage(
        String cursor,
        boolean hasMore,
        long totalEstimate,
        List<RedisKeySummary> keys) {

    public KeyScanPage {
        keys = keys == null ? List.of() : List.copyOf(keys);
    }
}
