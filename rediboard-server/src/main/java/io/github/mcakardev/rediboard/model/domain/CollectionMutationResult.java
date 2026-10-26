package io.github.mcakardev.rediboard.model.domain;

public record CollectionMutationResult(
        String key,
        long affectedCount) {
}
