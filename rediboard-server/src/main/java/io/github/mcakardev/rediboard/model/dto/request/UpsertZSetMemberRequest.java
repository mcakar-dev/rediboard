package io.github.mcakardev.rediboard.model.dto.request;

public record UpsertZSetMemberRequest(
        String member,
        Double score) {
}
