package io.github.mcakardev.rediboard.model.domain;

import org.apache.commons.lang3.StringUtils;

public record HashFieldDeleteCommand(
        String key,
        String field) {

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String BLANK_FIELD_MESSAGE = "Hash field name must not be blank";

    public HashFieldDeleteCommand {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        if (StringUtils.isBlank(field)) {
            throw new IllegalArgumentException(BLANK_FIELD_MESSAGE);
        }
    }
}
