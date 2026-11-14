package io.github.mcakardev.rediboard.model.dto.response;

public record KeyspaceDatabaseStatsResponse(long keys, long expires, long avgTtl) {
}
