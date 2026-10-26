package io.github.mcakardev.rediboard.model.dto.response;

public record CollectionMutationResponse(
        String key,
        long affectedCount) {
}
