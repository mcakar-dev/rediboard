package io.github.mcakardev.rediboard.model.dto.request;

import java.util.List;

public record CreateSavedViewRequest(
        String name,
        String instanceId,
        Integer database,
        String pattern,
        String excludePattern,
        String type,
        List<String> columns) {
}
