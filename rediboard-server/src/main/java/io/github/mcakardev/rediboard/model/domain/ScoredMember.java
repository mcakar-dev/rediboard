package io.github.mcakardev.rediboard.model.domain;

public record ScoredMember(
        String member,
        double score) {

    private static final String NULL_MEMBER_MESSAGE = "Sorted set member must not be null";
    private static final String NON_FINITE_SCORE_MESSAGE = "Sorted set score must be a finite number";

    public ScoredMember {
        if (member == null) {
            throw new IllegalArgumentException(NULL_MEMBER_MESSAGE);
        }
        if (!Double.isFinite(score)) {
            throw new IllegalArgumentException(NON_FINITE_SCORE_MESSAGE);
        }
    }
}
