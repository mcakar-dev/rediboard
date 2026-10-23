package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.dto.response.KeyScanResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeySummaryResponse;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class KeyMapperTest {

    private static final String SAMPLE_KEY = "user:101:profile";
    private static final String SAMPLE_TYPE = "hash";
    private static final long SAMPLE_TTL = 3600L;
    private static final String NEXT_CURSOR = "17";
    private static final long TOTAL_ESTIMATE = 15234L;

    private final KeyMapper mapper = new KeyMapperImpl();

    @Test
    void givenRedisKeySummary_whenToKeySummaryResponse_thenAllFieldsMapped() {
        RedisKeySummary summary = new RedisKeySummary(SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL);
        KeySummaryResponse expected = new KeySummaryResponse(SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL);

        KeySummaryResponse actual = mapper.toKeySummaryResponse(summary);

        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected);
    }

    @Test
    void givenNullRedisKeySummary_whenToKeySummaryResponse_thenReturnsNull() {
        Assertions.assertThat(mapper.toKeySummaryResponse(null)).isNull();
    }

    @Test
    void givenNullSummariesList_whenToKeySummaryResponseList_thenReturnsNull() {
        Assertions.assertThat(mapper.toKeySummaryResponseList(null)).isNull();
    }

    @Test
    void givenKeyScanPage_whenToKeyScanResponse_thenAllFieldsAndKeysMapped() {
        KeyScanPage page = new KeyScanPage(
                NEXT_CURSOR,
                true,
                TOTAL_ESTIMATE,
                List.of(new RedisKeySummary(SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL)));
        KeyScanResponse expected = new KeyScanResponse(
                NEXT_CURSOR,
                true,
                TOTAL_ESTIMATE,
                List.of(new KeySummaryResponse(SAMPLE_KEY, SAMPLE_TYPE, SAMPLE_TTL)));

        KeyScanResponse actual = mapper.toKeyScanResponse(page);

        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected);
    }

    @Test
    void givenNullKeyScanPage_whenToKeyScanResponse_thenReturnsNull() {
        Assertions.assertThat(mapper.toKeyScanResponse(null)).isNull();
    }
}
