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
    private static final char CARET_NEGATION = '^';
    private static final char RANGE_SEPARATOR = '-';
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
            if (patternIndex < pattern.length() && pattern.charAt(patternIndex) == STAR_WILDCARD) {
                starPatternIndex = patternIndex;
                starTextIndex = textIndex;
                patternIndex++;
            } else {
                int nextPatternIndex = matchSingleToken(pattern, patternIndex, text.charAt(textIndex));
                if (nextPatternIndex != UNSET_INDEX) {
                    patternIndex = nextPatternIndex;
                    textIndex++;
                } else if (starPatternIndex != UNSET_INDEX) {
                    patternIndex = starPatternIndex + 1;
                    starTextIndex++;
                    textIndex = starTextIndex;
                } else {
                    return false;
                }
            }
        }

        while (patternIndex < pattern.length() && pattern.charAt(patternIndex) == STAR_WILDCARD) {
            patternIndex++;
        }
        return patternIndex == pattern.length();
    }

    private static int matchSingleToken(String pattern, int patternIndex, char targetChar) {
        if (patternIndex >= pattern.length()) {
            return UNSET_INDEX;
        }
        char token = pattern.charAt(patternIndex);
        if (token == QUESTION_WILDCARD) {
            return patternIndex + 1;
        }
        if (token == ESCAPE_WILDCARD) {
            int escapedIndex = patternIndex + 1;
            if (escapedIndex < pattern.length() && pattern.charAt(escapedIndex) == targetChar) {
                return escapedIndex + 1;
            }
            return UNSET_INDEX;
        }
        if (token == OPEN_BRACKET_WILDCARD) {
            int closingIndex = findClosingBracket(pattern, patternIndex + 1);
            if (closingIndex != UNSET_INDEX) {
                return matchesCharacterClass(pattern, patternIndex + 1, closingIndex, targetChar)
                        ? closingIndex + 1
                        : UNSET_INDEX;
            }
        }
        return token == targetChar ? patternIndex + 1 : UNSET_INDEX;
    }

    private static int findClosingBracket(String pattern, int startIndex) {
        int index = startIndex;
        while (index < pattern.length()) {
            char current = pattern.charAt(index);
            if (current == CLOSE_BRACKET_WILDCARD) {
                return index;
            }
            if (current == ESCAPE_WILDCARD) {
                index += 2;
                continue;
            }
            index++;
        }
        return UNSET_INDEX;
    }

    private static boolean matchesCharacterClass(
            String pattern, int startIndex, int endIndex, char targetChar) {
        int index = startIndex;
        boolean negate = index < endIndex && pattern.charAt(index) == CARET_NEGATION;
        if (negate) {
            index++;
        }
        boolean matched = false;
        while (index < endIndex) {
            ClassToken startToken = readClassToken(pattern, index);
            if (startToken.nextIndex() + 1 < endIndex && pattern.charAt(startToken.nextIndex()) == RANGE_SEPARATOR) {
                ClassToken endToken = readClassToken(pattern, startToken.nextIndex() + 1);
                if (targetChar >= startToken.value() && targetChar <= endToken.value()) {
                    matched = true;
                }
                index = endToken.nextIndex();
                continue;
            }
            if (startToken.value() == targetChar) {
                matched = true;
            }
            index = startToken.nextIndex();
        }
        return negate != matched;
    }

    private static ClassToken readClassToken(String pattern, int index) {
        char current = pattern.charAt(index);
        if (current == ESCAPE_WILDCARD) {
            return new ClassToken(pattern.charAt(index + 1), index + 2);
        }
        return new ClassToken(current, index + 1);
    }

    private record ClassToken(char value, int nextIndex) {}
}
