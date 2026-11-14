package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import java.util.List;
import lombok.Builder;

@Builder
public record SavedView(
        String id,
        String name,
        String instanceId,
        int database,
        String pattern,
        String excludePattern,
        RedisDataType type,
        List<String> columns) {

    public SavedView {
        columns = columns == null ? List.of() : List.copyOf(columns);
    }
}
