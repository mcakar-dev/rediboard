package io.github.mcakardev.rediboard.model.dto.response;

public record KeySummaryResponse(
        String key,
        String type,
        long ttl) {}
