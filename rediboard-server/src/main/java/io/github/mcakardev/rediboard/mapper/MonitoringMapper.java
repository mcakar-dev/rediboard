package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.RedisInstanceInfo;
import io.github.mcakardev.rediboard.model.domain.RedisKeyspaceStats;
import io.github.mcakardev.rediboard.model.domain.RedisMetricsSnapshot;
import io.github.mcakardev.rediboard.model.dto.response.KeyspaceDatabaseStatsResponse;
import io.github.mcakardev.rediboard.model.dto.response.MetricsSnapshotResponse;
import io.github.mcakardev.rediboard.model.dto.response.RedisInfoResponse;
import java.util.Map;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface MonitoringMapper {

    RedisInfoResponse toInfoResponse(RedisInstanceInfo info);

    MetricsSnapshotResponse toMetricsSnapshotResponse(RedisMetricsSnapshot snapshot);

    KeyspaceDatabaseStatsResponse toKeyspaceDatabaseStatsResponse(RedisKeyspaceStats stats);

    Map<String, KeyspaceDatabaseStatsResponse> toKeyspaceResponseMap(Map<String, RedisKeyspaceStats> keyspace);
}
