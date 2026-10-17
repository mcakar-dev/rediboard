package io.github.mcakardev.rediboard.util;

import org.apache.commons.lang3.StringUtils;
import java.util.Locale;

public final class SlugUtils {

    private static final String DEFAULT_SLUG = "instance";
    private static final String NON_ALPHANUMERIC_REGEX = "[^a-z0-9]+";
    private static final String HYPHEN = "-";
    private static final char HYPHEN_CHAR = '-';

    private SlugUtils() {}

    public static String slugify(String value) {
        if (StringUtils.isBlank(value)) {
            return DEFAULT_SLUG;
        }

        String slug = value.trim().toLowerCase(Locale.ROOT).replaceAll(NON_ALPHANUMERIC_REGEX, HYPHEN);

        int start = 0;
        int end = slug.length();
        while (start < end && slug.charAt(start) == HYPHEN_CHAR) {
            start++;
        }
        while (end > start && slug.charAt(end - 1) == HYPHEN_CHAR) {
            end--;
        }

        String result = slug.substring(start, end);
        return StringUtils.isBlank(result) ? DEFAULT_SLUG : result;
    }
}
