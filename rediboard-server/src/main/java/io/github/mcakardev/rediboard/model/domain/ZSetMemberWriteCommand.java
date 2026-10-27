package io.github.mcakardev.rediboard.model.domain;

import org.apache.commons.lang3.StringUtils;

public record ZSetMemberWriteCommand(
        String key,
        String member,
        double score) {

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String BLANK_MEMBER_MESSAGE = "Sorted set member must not be blank";
    private static final String INVALID_SCORE_MESSAGE = "Sorted set score must be a finite number";

    public ZSetMemberWriteCommand {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        if (StringUtils.isBlank(member)) {
            throw new IllegalArgumentException(BLANK_MEMBER_MESSAGE);
        }
        if (!Double.isFinite(score)) {
            throw new IllegalArgumentException(INVALID_SCORE_MESSAGE);
        }
    }

    public static ZSetMemberWriteCommand of(String key, String member, Double score) {
        if (score == null) {
            throw new IllegalArgumentException(INVALID_SCORE_MESSAGE);
        }
        return new ZSetMemberWriteCommand(key, member, score);
    }
}
