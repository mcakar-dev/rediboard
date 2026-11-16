package io.github.mcakardev.rediboard.util;

import java.util.function.Predicate;
import org.apache.commons.lang3.StringUtils;

public final class GlobPatternMatcher {

    private static final Predicate<String> NEVER_MATCHES = key -> false;
    private static final char STAR_WILDCARD = '*';
    private static final char QUESTION_WILDCARD = '?';
    private static final char OPEN_BRACKET_WILDCARD = '[';
    private static final char CLOSE_BRACKET_WILDCARD = ']';
    private static final char ESCAPE_WILDCARD = '\\';
    private static final int UNSET_INDEX = -1;

    private GlobPatternMatcher() {}

    public static boolean containsGlobWildcards(String pattern) {
        if (StringUtils.isBlank(pattern)) {
            return false;
        }
        for (int index = 0; index < pattern.length(); index++) {
            char current = pattern.charAt(index);
            if (current == STAR_WILDCARD
                    || current == QUESTION_WILDCARD
                    || current == OPEN_BRACKET_WILDCARD
                    || current == CLOSE_BRACKET_WILDCARD
                    || current == ESCAPE_WILDCARD) {
                return true;
            }
        }
        return false;
    }

    public static Predicate<String> createExcludePredicate(String globPattern) {
        if (StringUtils.isBlank(globPattern)) {
            return NEVER_MATCHES;
        }
        String normalized = globPattern.trim();
        return key -> key != null && matchesGlob(normalized, key);
    }

    static boolean matchesGlob(String pattern, String text) {
        int patternIndex = 0;
        int textIndex = 0;
        int starPatternIndex = UNSET_INDEX;
        int starTextIndex = 0;

        while (textIndex < text.length()) {
            if (patternIndex < pattern.length()
                    && (pattern.charAt(patternIndex) == QUESTION_WILDCARD
                            || pattern.charAt(patternIndex) == text.charAt(textIndex))) {
                patternIndex++;
                textIndex++;
            } else if (patternIndex < pattern.length() && pattern.charAt(patternIndex) == STAR_WILDCARD) {
                starPatternIndex = patternIndex;
                starTextIndex = textIndex;
                patternIndex++;
            } else if (starPatternIndex != UNSET_INDEX) {
                patternIndex = starPatternIndex + 1;
                starTextIndex++;
                textIndex = starTextIndex;
            } else {
                return false;
            }
        }

        while (patternIndex < pattern.length() && pattern.charAt(patternIndex) == STAR_WILDCARD) {
            patternIndex++;
        }
        return patternIndex == pattern.length();
    }
}
