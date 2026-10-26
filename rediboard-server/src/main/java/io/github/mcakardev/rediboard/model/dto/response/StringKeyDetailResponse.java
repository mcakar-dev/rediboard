package io.github.mcakardev.rediboard.model.dto.response;

public record StringKeyDetailResponse(
        String key,
        String type,
        long ttl,
        long size,
        long memoryUsageBytes,
        String encoding,
        boolean valueTruncated,
        String value) implements KeyDetailResponse {
}
