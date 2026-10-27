package io.github.mcakardev.rediboard.model.dto.request;

import java.util.List;

public record PushListElementsRequest(
        String position,
        List<String> values) {

    public PushListElementsRequest {
        values = values == null ? null : List.copyOf(values);
    }
}
