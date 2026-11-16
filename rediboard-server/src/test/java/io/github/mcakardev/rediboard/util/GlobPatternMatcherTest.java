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
                GlobPatternMatcher.createExcludePredicate(" session:*:temp.?[1]* ");
        Assertions.assertThat(globPredicate.test("session:abc:temp.x[1]")).isTrue();
        Assertions.assertThat(globPredicate.test("session:abc:temp.x[1]:extra")).isTrue();
        Assertions.assertThat(globPredicate.test("session:abc:active")).isFalse();
        Assertions.assertThat(globPredicate.test("other:abc:temp.x[1]")).isFalse();
        Assertions.assertThat(globPredicate.test("session:abc")).isFalse();
        Assertions.assertThat(globPredicate.test(null)).isFalse();

        Predicate<String> pathologicalPattern =
                GlobPatternMatcher.createExcludePredicate("*a*a*a*a*a*a*a*a*a*a*b");
        Assertions.assertThat(pathologicalPattern.test("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaac"))
                .isFalse();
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
