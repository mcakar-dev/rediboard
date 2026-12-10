package io.github.mcakardev.rediboard.model.dto.request;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record PushListElementsRequest(
        String position,
        List<String> values) {

    public PushListElementsRequest {
        values = values == null ? null : Collections.unmodifiableList(new ArrayList<>(values));
    }
}
