package io.github.mcakardev.rediboard.model.dto.request;

public record CreateStringKeyRequest(
        String key,
        String type,
        String value,
        Long ttl) {
}
