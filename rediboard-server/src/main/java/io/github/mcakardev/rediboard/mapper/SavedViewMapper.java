package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.SavedView;
import io.github.mcakardev.rediboard.model.dto.response.SavedViewResponse;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SavedViewMapper {

    SavedViewResponse toSavedViewResponse(SavedView savedView);

    default String mapDataType(RedisDataType type) {
        return type == null ? null : type.value();
    }
}
