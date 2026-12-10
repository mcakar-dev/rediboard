package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class KeyScanQueryTest {

    private static final String CUSTOM_PATTERN = " user:* ";
    private static final String TRIMMED_PATTERN = "user:*";
    private static final String CUSTOM_CURSOR = " 42 ";
    private static final String TRIMMED_CURSOR = "42";
    private static final int VALID_COUNT = 50;
    private static final long TOTAL_ESTIMATE = 120L;
    private static final String SAMPLE_KEY = "user:1";
    private static final long SAMPLE_TTL = 60L;

    @Test
    void givenValidParameters_whenOf_thenNormalizesPatternCursorAndType() {
        KeyScanQuery actual = KeyScanQuery.of(CUSTOM_PATTERN, " HASH ", CUSTOM_CURSOR, VALID_COUNT);
        KeyScanQuery expected = new KeyScanQuery(TRIMMED_PATTERN, RedisDataType.HASH, TRIMMED_CURSOR, VALID_COUNT);

        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected);

        KeyScanQuery withExclude =
                KeyScanQuery.of(CUSTOM_PATTERN, " *:temp ", " HASH ", CUSTOM_CURSOR, VALID_COUNT);
        Assertions.assertThat(withExclude.excludePattern()).isEqualTo("*:temp");
    }

    @Test
    void givenBlankPatternBlankTypeAndBlankCursor_whenOf_thenFallsBackToDefaults() {
        KeyScanQuery actual =
                KeyScanQuery.of(StringUtils.EMPTY, StringUtils.EMPTY, StringUtils.EMPTY, KeyScanQuery.DEFAULT_COUNT);
        KeyScanQuery expected = new KeyScanQuery(
                KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, KeyScanQuery.DEFAULT_COUNT);

        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected);
    }

    @Test
    void givenAllFilterableTypes_whenParseFilterType_thenReturnsMatchingEnum() {
        Assertions.assertThat(RedisDataType.parseFilterType("string")).isEqualTo(RedisDataType.STRING);
        Assertions.assertThat(RedisDataType.parseFilterType("HASH")).isEqualTo(RedisDataType.HASH);
        Assertions.assertThat(RedisDataType.parseFilterType("list")).isEqualTo(RedisDataType.LIST);
        Assertions.assertThat(RedisDataType.parseFilterType("set")).isEqualTo(RedisDataType.SET);
        Assertions.assertThat(RedisDataType.parseFilterType("zset")).isEqualTo(RedisDataType.ZSET);
        Assertions.assertThat(RedisDataType.parseFilterType("stream")).isEqualTo(RedisDataType.STREAM);
        Assertions.assertThat(RedisDataType.parseFilterType(null)).isNull();
    }

    @Test
    void givenRedisTypeOutputs_whenFromRedisType_thenResolvesExpectedEnum() {
        Assertions.assertThat(RedisDataType.fromRedisType("none")).isEqualTo(RedisDataType.NONE);
        Assertions.assertThat(RedisDataType.fromRedisType("hyperloglog")).isEqualTo(RedisDataType.UNKNOWN);
        Assertions.assertThat(RedisDataType.fromRedisType(StringUtils.EMPTY)).isEqualTo(RedisDataType.UNKNOWN);
        Assertions.assertThat(RedisDataType.fromRedisType(null)).isEqualTo(RedisDataType.UNKNOWN);
    }

    @Test
    void givenUnsupportedFilterType_whenOf_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(
                        () -> KeyScanQuery.of(KeyScanQuery.DEFAULT_PATTERN, "none", KeyScanQuery.INITIAL_CURSOR, VALID_COUNT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported Redis data type filter: none");

        Assertions.assertThatThrownBy(
                        () -> KeyScanQuery.of(KeyScanQuery.DEFAULT_PATTERN, "bitmap", KeyScanQuery.INITIAL_CURSOR, VALID_COUNT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported Redis data type filter: bitmap");
    }

    @Test
    void givenNonFilterableEnumDirectly_whenConstructKeyScanQuery_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> new KeyScanQuery(
                        KeyScanQuery.DEFAULT_PATTERN, RedisDataType.NONE, KeyScanQuery.INITIAL_CURSOR, VALID_COUNT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported Redis data type filter: none");
    }

    @Test
    void givenNonNumericCursor_whenConstructKeyScanQuery_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> new KeyScanQuery(
                        KeyScanQuery.DEFAULT_PATTERN, null, "-1", VALID_COUNT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN cursor must be a non-negative integer, got: -1");

        Assertions.assertThatThrownBy(() -> new KeyScanQuery(
                        KeyScanQuery.DEFAULT_PATTERN, null, "abc", VALID_COUNT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN cursor must be a non-negative integer, got: abc");

        Assertions.assertThatThrownBy(() -> new KeyScanQuery(
                        KeyScanQuery.DEFAULT_PATTERN, null, "\u0661\u0662\u0663", VALID_COUNT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN cursor must be a non-negative integer");

        Assertions.assertThatThrownBy(() -> new KeyScanQuery(
                        KeyScanQuery.DEFAULT_PATTERN, null, "99999999999999999999999", VALID_COUNT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN cursor must be a non-negative integer");

        Assertions.assertThat(KeyScanQuery.isValidUnsignedCursor(StringUtils.EMPTY)).isFalse();
        Assertions.assertThat(KeyScanQuery.isValidUnsignedCursor("18446744073709551615")).isTrue();
    }

    @Test
    void givenOutOfBoundsCount_whenConstructKeyScanQuery_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> new KeyScanQuery(
                        KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN count must be between 1 and 1000, got: 0");

        Assertions.assertThatThrownBy(() -> new KeyScanQuery(
                        KeyScanQuery.DEFAULT_PATTERN, null, KeyScanQuery.INITIAL_CURSOR, 1001))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN count must be between 1 and 1000, got: 1001");

        String oversized = StringUtils.repeat('a', KeyScanQuery.MAX_PATTERN_LENGTH + 1);
        Assertions.assertThatThrownBy(() -> new KeyScanQuery(
                        oversized, null, null, KeyScanQuery.INITIAL_CURSOR, VALID_COUNT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN pattern length must not exceed 512 characters");

        Assertions.assertThatThrownBy(() -> new KeyScanQuery(
                        KeyScanQuery.DEFAULT_PATTERN, oversized, null, KeyScanQuery.INITIAL_CURSOR, VALID_COUNT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN excludePattern length must not exceed 512 characters");
    }

    @Test
    void givenNullOrMutableKeysList_whenConstructKeyScanPage_thenDefensivelyCopiesToImmutableList() {
        KeyScanPage emptyPage = new KeyScanPage(KeyScanQuery.INITIAL_CURSOR, false, 0L, null);
        Assertions.assertThat(emptyPage.keys()).isEmpty();

        List<RedisKeySummary> mutable = new ArrayList<>();
        mutable.add(new RedisKeySummary(SAMPLE_KEY, RedisDataType.STRING.value(), SAMPLE_TTL));
        KeyScanPage page = new KeyScanPage(TRIMMED_CURSOR, true, TOTAL_ESTIMATE, mutable);
        mutable.clear();

        Assertions.assertThat(page.keys())
                .usingRecursiveComparison()
                .isEqualTo(List.of(new RedisKeySummary(SAMPLE_KEY, RedisDataType.STRING.value(), SAMPLE_TTL)));
        Assertions.assertThatThrownBy(() -> page.keys().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
