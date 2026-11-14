package io.github.mcakardev.rediboard.model.dto.response;

import java.util.List;

public record SavedViewResponse(
        String id,
        String name,
        String instanceId,
        int database,
        String pattern,
        String excludePattern,
        String type,
        List<String> columns) {

    public SavedViewResponse {
        columns = columns == null ? List.of() : List.copyOf(columns);
    }
}
