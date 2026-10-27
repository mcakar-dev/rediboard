package io.github.mcakardev.rediboard.model.dto.response;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record StreamEntryResponse(String id, Map<String, String> fields) {

    public StreamEntryResponse {
        fields = fields == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }
}
