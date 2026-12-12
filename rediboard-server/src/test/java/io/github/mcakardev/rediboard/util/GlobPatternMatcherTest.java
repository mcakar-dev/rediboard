package io.github.mcakardev.rediboard.util;

import java.util.function.Predicate;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class GlobPatternMatcherTest {

    @Test
    void givenBlankOrValidGlobPatterns_whenCreateExcludePredicate_thenEvaluatesKeysWithoutBacktracking() {
        Predicate<String> blankPredicate = GlobPatternMatcher.createExcludePredicate(StringUtils.EMPTY);
        Assertions.assertThat(blankPredicate.test("session:123")).isFalse();

        Predicate<String> globPredicate =
                GlobPatternMatcher.createExcludePredicate(" session:*:temp.?[0-9]* ");
        Assertions.assertThat(globPredicate.test("session:abc:temp.x5")).isTrue();
        Assertions.assertThat(globPredicate.test("session:abc:temp.x5:extra")).isTrue();
        Assertions.assertThat(globPredicate.test("session:abc:temp.xa")).isFalse();
        Assertions.assertThat(globPredicate.test("session:abc:active")).isFalse();
        Assertions.assertThat(globPredicate.test("other:abc:temp.x5")).isFalse();
        Assertions.assertThat(globPredicate.test("session:abc")).isFalse();
        Assertions.assertThat(globPredicate.test(null)).isFalse();

        Predicate<String> pathologicalPattern =
                GlobPatternMatcher.createExcludePredicate("*a*a*a*a*a*a*a*a*a*a*b");
        Assertions.assertThat(pathologicalPattern.test("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaac"))
                .isFalse();
    }

    @Test
    void givenRedisCharacterClassesAndEscapes_whenMatched_thenFollowsRedisGlobSemantics() {
        Predicate<String> charSetPredicate = GlobPatternMatcher.createExcludePredicate("h[ae]llo");
        Assertions.assertThat(charSetPredicate.test("hallo")).isTrue();
        Assertions.assertThat(charSetPredicate.test("hello")).isTrue();
        Assertions.assertThat(charSetPredicate.test("hillo")).isFalse();

        Predicate<String> negatedPredicate = GlobPatternMatcher.createExcludePredicate("h[^e]llo");
        Assertions.assertThat(negatedPredicate.test("hallo")).isTrue();
        Assertions.assertThat(negatedPredicate.test("hello")).isFalse();

        Predicate<String> escapedStarPredicate = GlobPatternMatcher.createExcludePredicate("user\\*\\[*\\]");
        Assertions.assertThat(escapedStarPredicate.test("user*[123]")).isTrue();
        Assertions.assertThat(escapedStarPredicate.test("userA[123]")).isFalse();

        Predicate<String> escapedInClassPredicate = GlobPatternMatcher.createExcludePredicate("item:[\\]]");
        Assertions.assertThat(escapedInClassPredicate.test("item:]")).isTrue();
        Assertions.assertThat(escapedInClassPredicate.test("item:x")).isFalse();

        Predicate<String> trailingEscapePredicate = GlobPatternMatcher.createExcludePredicate("key\\");
        Assertions.assertThat(trailingEscapePredicate.test("key\\")).isFalse();

        Predicate<String> unclosedBracketPredicate = GlobPatternMatcher.createExcludePredicate("arr:[1");
        Assertions.assertThat(unclosedBracketPredicate.test("arr:[1")).isTrue();
        Assertions.assertThat(unclosedBracketPredicate.test("arr:1")).isFalse();

        Predicate<String> rangeOrderPredicate = GlobPatternMatcher.createExcludePredicate("[z-a]");
        Assertions.assertThat(rangeOrderPredicate.test("m")).isFalse();

        Predicate<String> escapedRangeEndPredicate = GlobPatternMatcher.createExcludePredicate("[Z-\\]]");
        Assertions.assertThat(escapedRangeEndPredicate.test("]")).isTrue();
        Assertions.assertThat(escapedRangeEndPredicate.test("\\")).isTrue();
        Assertions.assertThat(escapedRangeEndPredicate.test("^")).isFalse();

        Predicate<String> escapedRangeStartPredicate = GlobPatternMatcher.createExcludePredicate("[\\[-a]");
        Assertions.assertThat(escapedRangeStartPredicate.test("]")).isTrue();
        Assertions.assertThat(escapedRangeStartPredicate.test("[")).isTrue();
        Assertions.assertThat(escapedRangeStartPredicate.test("Z")).isFalse();

        Predicate<String> trailingHyphenPredicate = GlobPatternMatcher.createExcludePredicate("[a-]");
        Assertions.assertThat(trailingHyphenPredicate.test("a")).isTrue();
        Assertions.assertThat(trailingHyphenPredicate.test("-")).isTrue();
        Assertions.assertThat(trailingHyphenPredicate.test("b")).isFalse();
    }

    @Test
    void givenPatternsWithAndWithoutRedisGlobCharacters_whenContainsGlobWildcards_thenReturnsExpectedBoolean() {
        Assertions.assertThat(GlobPatternMatcher.containsGlobWildcards(null)).isFalse();
        Assertions.assertThat(GlobPatternMatcher.containsGlobWildcards(StringUtils.EMPTY)).isFalse();
        Assertions.assertThat(
                        GlobPatternMatcher.containsGlobWildcards("schedule_master_lock:jsure-digital-services"))
                .isFalse();
        Assertions.assertThat(GlobPatternMatcher.containsGlobWildcards("user:*")).isTrue();
        Assertions.assertThat(GlobPatternMatcher.containsGlobWildcards("user:?")).isTrue();
        Assertions.assertThat(GlobPatternMatcher.containsGlobWildcards("user:[0-9]")).isTrue();
        Assertions.assertThat(GlobPatternMatcher.containsGlobWildcards("user:]")).isTrue();
        Assertions.assertThat(GlobPatternMatcher.containsGlobWildcards("user\\*1")).isTrue();
    }
}
