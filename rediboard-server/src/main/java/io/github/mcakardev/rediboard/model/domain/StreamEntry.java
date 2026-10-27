package io.github.mcakardev.rediboard.model.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;

public record StreamEntry(String id, Map<String, String> fields) {

    private static final String BLANK_ID_MESSAGE = "Stream entry ID must not be blank";

    public StreamEntry {
        if (StringUtils.isBlank(id)) {
            throw new IllegalArgumentException(BLANK_ID_MESSAGE);
        }
        id = id.trim();
        fields = fields == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }
}
