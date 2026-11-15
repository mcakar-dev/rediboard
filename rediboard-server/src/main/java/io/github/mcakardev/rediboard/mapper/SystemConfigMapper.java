package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.SystemConfig;
import io.github.mcakardev.rediboard.model.dto.response.SystemConfigResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SystemConfigMapper {

    SystemConfigResponse toResponse(SystemConfig config);
}
