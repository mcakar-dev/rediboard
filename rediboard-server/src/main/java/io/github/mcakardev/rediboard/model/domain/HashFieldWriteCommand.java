package io.github.mcakardev.rediboard.model.domain;

import org.apache.commons.lang3.StringUtils;

public record HashFieldWriteCommand(
        String key,
        String field,
        String value) {

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String BLANK_FIELD_MESSAGE = "Hash field name must not be blank";
    private static final String VALUE_NULL_MESSAGE = "Hash field value must not be null";

    public HashFieldWriteCommand {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        if (StringUtils.isBlank(field)) {
            throw new IllegalArgumentException(BLANK_FIELD_MESSAGE);
        }
        if (value == null) {
            throw new IllegalArgumentException(VALUE_NULL_MESSAGE);
        }
    }
}
