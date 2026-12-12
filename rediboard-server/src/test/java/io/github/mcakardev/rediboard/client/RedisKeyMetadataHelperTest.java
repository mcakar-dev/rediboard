package io.github.mcakardev.rediboard.client;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class RedisKeyMetadataHelperTest {

    private static final String SAMPLE_KEY = "big:collection";

    @Test
    void givenNullAndUtf8Strings_whenUtf8ByteLength_thenReturnsAccurateByteCount() {
        Assertions.assertThat(RedisKeyMetadataHelper.utf8ByteLength(null)).isZero();
        Assertions.assertThat(RedisKeyMetadataHelper.utf8ByteLength("abc")).isEqualTo(3L);
        Assertions.assertThat(RedisKeyMetadataHelper.utf8ByteLength("\u00e9")).isEqualTo(2L);
    }

    @Test
    void givenPageByteTotals_whenVerifyHardPageByteLimit_thenAllowsWithinCapAndRejectsAboveCap() {
        Assertions.assertThatCode(() -> RedisKeyMetadataHelper.verifyHardPageByteLimit(
                        SAMPLE_KEY, RedisKeyMetadataHelper.MAX_SINGLE_PAGE_HARD_BYTES))
                .doesNotThrowAnyException();

        Assertions.assertThatThrownBy(() -> RedisKeyMetadataHelper.verifyHardPageByteLimit(
                        SAMPLE_KEY, RedisKeyMetadataHelper.MAX_SINGLE_PAGE_HARD_BYTES + 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exceeds maximum loadable limit");
    }
}
