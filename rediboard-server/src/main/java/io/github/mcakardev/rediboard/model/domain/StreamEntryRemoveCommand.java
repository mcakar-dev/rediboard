package io.github.mcakardev.rediboard.model.domain;

import org.apache.commons.lang3.StringUtils;

public record StreamEntryRemoveCommand(String key, String id) {

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String BLANK_ID_MESSAGE = "Stream entry ID must not be blank";

    public StreamEntryRemoveCommand {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        if (StringUtils.isBlank(id)) {
            throw new IllegalArgumentException(BLANK_ID_MESSAGE);
        }
        id = id.trim();
    }
}
