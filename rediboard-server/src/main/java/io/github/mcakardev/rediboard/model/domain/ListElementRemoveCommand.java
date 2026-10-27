package io.github.mcakardev.rediboard.model.domain;

import org.apache.commons.lang3.StringUtils;

public record ListElementRemoveCommand(
        String key,
        String value,
        long count) {

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String NULL_VALUE_MESSAGE = "List element value must not be null";

    public ListElementRemoveCommand {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        if (value == null) {
            throw new IllegalArgumentException(NULL_VALUE_MESSAGE);
        }
    }
}
