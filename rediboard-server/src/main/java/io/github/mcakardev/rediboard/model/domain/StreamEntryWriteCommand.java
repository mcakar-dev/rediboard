package io.github.mcakardev.rediboard.model.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;

public record StreamEntryWriteCommand(String key, String id, Map<String, String> fields) {

    public static final String AUTO_GENERATE_ID = "*";
    public static final int MAX_FIELDS_PER_ENTRY = 256;

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String EMPTY_FIELDS_MESSAGE = "Stream entry fields must not be empty";
    private static final String TOO_MANY_FIELDS_TEMPLATE =
            "Stream entry field count must not exceed %d, got: %d";
    private static final String BLANK_FIELD_NAME_MESSAGE = "Stream field name must not be blank";
    private static final String NULL_FIELD_VALUE_MESSAGE = "Stream field value must not be null";

    public StreamEntryWriteCommand {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        id = StringUtils.isBlank(id) ? AUTO_GENERATE_ID : id.trim();
        if (fields == null || fields.isEmpty()) {
            throw new IllegalArgumentException(EMPTY_FIELDS_MESSAGE);
        }
        if (fields.size() > MAX_FIELDS_PER_ENTRY) {
            throw new IllegalArgumentException(
                    TOO_MANY_FIELDS_TEMPLATE.formatted(MAX_FIELDS_PER_ENTRY, fields.size()));
        }
        Map<String, String> validated = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : fields.entrySet()) {
            if (StringUtils.isBlank(entry.getKey())) {
                throw new IllegalArgumentException(BLANK_FIELD_NAME_MESSAGE);
            }
            if (entry.getValue() == null) {
                throw new IllegalArgumentException(NULL_FIELD_VALUE_MESSAGE);
            }
            validated.put(entry.getKey(), entry.getValue());
        }
        fields = Collections.unmodifiableMap(validated);
    }
}
