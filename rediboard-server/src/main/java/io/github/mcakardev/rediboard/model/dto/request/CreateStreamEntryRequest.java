package io.github.mcakardev.rediboard.model.dto.request;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record CreateStreamEntryRequest(String id, Map<String, String> fields) {

    public CreateStreamEntryRequest {
        fields = fields == null
                ? null
                : Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }
}
