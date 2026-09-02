package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.dto.response.InstanceSummaryResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface InstanceMapper {

    InstanceSummaryResponse toResponse(RedisInstance instance);
}
