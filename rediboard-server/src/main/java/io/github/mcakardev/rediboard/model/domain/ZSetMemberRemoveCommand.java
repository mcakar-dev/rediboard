package io.github.mcakardev.rediboard.model.domain;

import org.apache.commons.lang3.StringUtils;

public record ZSetMemberRemoveCommand(
        String key,
        String member) {

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String BLANK_MEMBER_MESSAGE = "Sorted set member must not be blank";

    public ZSetMemberRemoveCommand {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        if (StringUtils.isBlank(member)) {
            throw new IllegalArgumentException(BLANK_MEMBER_MESSAGE);
        }
    }
}
