package io.github.mcakardev.rediboard.model.domain;

import java.util.List;
import org.apache.commons.lang3.StringUtils;

public record SetMembersWriteCommand(
        String key,
        List<String> members) {

    public static final int MAX_BATCH_SIZE = 1_000;

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String EMPTY_MEMBERS_MESSAGE = "Set members list must not be empty";
    private static final String TOO_MANY_MEMBERS_TEMPLATE =
            "Set add batch size must not exceed %d members, got: %d";
    private static final String BLANK_MEMBER_MESSAGE = "Set member must not be blank";

    public SetMembersWriteCommand {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        if (members == null || members.isEmpty()) {
            throw new IllegalArgumentException(EMPTY_MEMBERS_MESSAGE);
        }
        if (members.size() > MAX_BATCH_SIZE) {
            throw new IllegalArgumentException(
                    TOO_MANY_MEMBERS_TEMPLATE.formatted(MAX_BATCH_SIZE, members.size()));
        }
        for (String member : members) {
            if (StringUtils.isBlank(member)) {
                throw new IllegalArgumentException(BLANK_MEMBER_MESSAGE);
            }
        }
        members = List.copyOf(members);
    }
}
