package io.github.mcakardev.rediboard.util;

import java.util.Locale;
import org.springframework.util.StringUtils;

public final class SlugUtils {

    private static final String DEFAULT_SLUG = "instance";

    private SlugUtils() {}

    public static String slugify(String value) {
        if (!StringUtils.hasText(value)) {
            return DEFAULT_SLUG;
        }

        String slug = value.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");

        int start = 0;
        int end = slug.length();
        while (start < end && slug.charAt(start) == '-') {
            start++;
        }
        while (end > start && slug.charAt(end - 1) == '-') {
            end--;
        }

        String result = slug.substring(start, end);
        return result.isEmpty() ? DEFAULT_SLUG : result;
    }
}
