package io.github.mcakardev.rediboard.model.dto.request;

public record UpsertHashFieldRequest(
        String field,
        String value) {
}
