package io.github.mcakardev.rediboard.model.dto.request;

public record UpdateListElementRequest(
        long index,
        String value) {
}
