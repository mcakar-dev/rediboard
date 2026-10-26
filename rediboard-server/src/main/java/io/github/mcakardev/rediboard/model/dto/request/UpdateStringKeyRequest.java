package io.github.mcakardev.rediboard.model.dto.request;

public record UpdateStringKeyRequest(
        String value,
        Long ttl) {
}
