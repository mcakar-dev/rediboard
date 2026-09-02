package io.github.mcakardev.rediboard.util;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class SlugUtilsTest {

    @Test
    void givenNameWithSpacesAndCasing_whenSlugify_thenReturnsLowercaseHyphenated() {
        String result = SlugUtils.slugify("Local Redis");

        Assertions.assertThat(result).isEqualTo("local-redis");
    }

    @Test
    void givenNameWithSpecialCharacters_whenSlugify_thenNonAlphanumericCollapsedToHyphen() {
        String result = SlugUtils.slugify("Prod: Redis #1 (EU)");

        Assertions.assertThat(result).isEqualTo("prod-redis-1-eu");
    }

    @Test
    void givenNameWithLeadingAndTrailingSpaces_whenSlugify_thenNoLeadingOrTrailingHyphen() {
        String result = SlugUtils.slugify("  Staging Redis!!  ");

        Assertions.assertThat(result).isEqualTo("staging-redis");
    }

    @Test
    void givenNameWithLeadingPunctuation_whenSlugify_thenLeadingHyphenStripped() {
        String result = SlugUtils.slugify("!!!Redis");

        Assertions.assertThat(result).isEqualTo("redis");
    }

    @Test
    void givenNameWithOnlyPunctuation_whenSlugify_thenReturnsDefaultSlug() {
        String result = SlugUtils.slugify("!!!");

        Assertions.assertThat(result).isEqualTo("instance");
    }

    @Test
    void givenNullName_whenSlugify_thenReturnsDefaultSlug() {
        String result = SlugUtils.slugify(null);

        Assertions.assertThat(result).isEqualTo("instance");
    }

    @Test
    void givenBlankName_whenSlugify_thenReturnsDefaultSlug() {
        String result = SlugUtils.slugify("   ");

        Assertions.assertThat(result).isEqualTo("instance");
    }
}
