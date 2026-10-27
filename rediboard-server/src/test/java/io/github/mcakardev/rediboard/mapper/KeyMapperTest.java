package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.RedisHashKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.domain.RedisListKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisStreamKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisZSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.ScoredMember;
import io.github.mcakardev.rediboard.model.domain.StreamEntry;
import io.github.mcakardev.rediboard.model.domain.StreamEntryCreatedResult;
import io.github.mcakardev.rediboard.model.dto.response.BulkKeyOperationResponse;
import io.github.mcakardev.rediboard.model.dto.response.CollectionMutationResponse;
import io.github.mcakardev.rediboard.model.dto.response.HashKeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeyScanResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeySummaryResponse;
import io.github.mcakardev.rediboard.model.dto.response.ListKeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.ScoredMemberResponse;
import io.github.mcakardev.rediboard.model.dto.response.SetKeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.StreamEntryCreatedResponse;
import io.github.mcakardev.rediboard.model.dto.response.StreamEntryResponse;
import io.github.mcakardev.rediboard.model.dto.response.StreamKeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.StringKeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.ZSetKeyDetailResponse;
import io.github.mcakardev.rediboard.model.enums.BulkOperationType;
import java.util.List;
import java.util.Map;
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

    @Test
    void givenRedisStringKeyDetail_whenToKeyDetailResponse_thenAllFieldsMapped() {
        RedisStringKeyDetail detail = new RedisStringKeyDetail(
                "session:abc", "string", 120L, 14L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "{\"ok\":true}");
        StringKeyDetailResponse expected = new StringKeyDetailResponse(
                "session:abc", "string", 120L, 14L, 64L, RedisStringKeyDetail.UTF8_ENCODING, false, "{\"ok\":true}");

        KeyDetailResponse actual = mapper.toKeyDetailResponse(detail);

        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected);
    }

    @Test
    void givenNullRedisStringKeyDetail_whenToStringKeyDetailResponse_thenReturnsNull() {
        Assertions.assertThat(mapper.toStringKeyDetailResponse(null)).isNull();
        Assertions.assertThat(mapper.toKeyDetailResponse(null)).isNull();
    }

    @Test
    void givenRedisHashKeyDetail_whenToKeyDetailResponse_thenAllFieldsMapped() {
        RedisHashKeyDetail detail = new RedisHashKeyDetail(
                SAMPLE_KEY, "hash", -1L, 2L, 128L, "0", false, Map.of("name", "Alice"));
        HashKeyDetailResponse expected = new HashKeyDetailResponse(
                SAMPLE_KEY, "hash", -1L, 2L, 128L, "0", false, Map.of("name", "Alice"));

        KeyDetailResponse actual = mapper.toKeyDetailResponse(detail);

        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected);
        Assertions.assertThat(mapper.toHashKeyDetailResponse(null)).isNull();
    }

    @Test
    void givenRedisSetKeyDetail_whenToKeyDetailResponse_thenAllFieldsMapped() {
        RedisSetKeyDetail detail = new RedisSetKeyDetail(
                "user:101:roles", "set", -1L, 2L, 96L, "0", false, List.of("ADMIN", "USER"));
        SetKeyDetailResponse expected = new SetKeyDetailResponse(
                "user:101:roles", "set", -1L, 2L, 96L, "0", false, List.of("ADMIN", "USER"));

        KeyDetailResponse actual = mapper.toKeyDetailResponse(detail);

        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected);
        Assertions.assertThat(mapper.toSetKeyDetailResponse(null)).isNull();
    }

    @Test
    void givenRedisListAndZSetKeyDetail_whenToKeyDetailResponse_thenAllFieldsMapped() {
        RedisListKeyDetail listDetail = new RedisListKeyDetail(
                "jobs:pending", "list", 60L, 5L, 128L, 0L, 2, true, List.of("job-1", "job-2"));
        ListKeyDetailResponse expectedList = new ListKeyDetailResponse(
                "jobs:pending", "list", 60L, 5L, 128L, 0L, 2, true, List.of("job-1", "job-2"));

        RedisZSetKeyDetail zSetDetail = new RedisZSetKeyDetail(
                "leaderboard:global",
                "zset",
                -1L,
                1L,
                160L,
                "0",
                false,
                List.of(new ScoredMember("alice", 99.5)));
        ZSetKeyDetailResponse expectedZSet = new ZSetKeyDetailResponse(
                "leaderboard:global",
                "zset",
                -1L,
                1L,
                160L,
                "0",
                false,
                List.of(new ScoredMemberResponse("alice", 99.5)));

        Assertions.assertThat(mapper.toKeyDetailResponse(listDetail))
                .usingRecursiveComparison()
                .isEqualTo(expectedList);
        Assertions.assertThat(mapper.toKeyDetailResponse(zSetDetail))
                .usingRecursiveComparison()
                .isEqualTo(expectedZSet);
        Assertions.assertThat(mapper.toListKeyDetailResponse(null)).isNull();
        Assertions.assertThat(mapper.toScoredMemberResponse(null)).isNull();
        Assertions.assertThat(mapper.toScoredMemberResponseList(null)).isNull();
        Assertions.assertThat(mapper.toZSetKeyDetailResponse(null)).isNull();
    }

    @Test
    void givenRedisStreamKeyDetailAndCreatedResult_whenToResponses_thenAllFieldsMapped() {
        RedisStreamKeyDetail streamDetail = new RedisStreamKeyDetail(
                "events:orders",
                "stream",
                -1L,
                1L,
                256L,
                "-",
                "+",
                null,
                false,
                List.of(new StreamEntry("1700000000000-0", Map.of("orderId", "101"))));
        StreamKeyDetailResponse expectedStream = new StreamKeyDetailResponse(
                "events:orders",
                "stream",
                -1L,
                1L,
                256L,
                "-",
                "+",
                null,
                false,
                List.of(new StreamEntryResponse("1700000000000-0", Map.of("orderId", "101"))));
        StreamEntryCreatedResult createdResult =
                new StreamEntryCreatedResult("events:orders", "1700000000000-0");
        StreamEntryCreatedResponse expectedCreated =
                new StreamEntryCreatedResponse("events:orders", "1700000000000-0");

        Assertions.assertThat(mapper.toKeyDetailResponse(streamDetail))
                .usingRecursiveComparison()
                .isEqualTo(expectedStream);
        Assertions.assertThat(mapper.toStreamEntryCreatedResponse(createdResult))
                .usingRecursiveComparison()
                .isEqualTo(expectedCreated);
        Assertions.assertThat(mapper.toStreamEntryResponse(null)).isNull();
        Assertions.assertThat(mapper.toStreamEntryResponseList(null)).isNull();
        Assertions.assertThat(mapper.toStreamKeyDetailResponse(null)).isNull();
        Assertions.assertThat(mapper.toStreamEntryCreatedResponse(null)).isNull();
    }

    @Test
    void givenCollectionMutationResult_whenToCollectionMutationResponse_thenAllFieldsMapped() {
        CollectionMutationResult result = new CollectionMutationResult(SAMPLE_KEY, 1L);
        CollectionMutationResponse expected = new CollectionMutationResponse(SAMPLE_KEY, 1L);

        CollectionMutationResponse actual = mapper.toCollectionMutationResponse(result);

        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected);
        Assertions.assertThat(mapper.toCollectionMutationResponse(null)).isNull();
    }

    @Test
    void givenBulkKeyOperationResult_whenToBulkKeyOperationResponse_thenAllFieldsMapped() {
        BulkKeyOperationResult result = new BulkKeyOperationResult(BulkOperationType.DELETE, 3, 2L);
        BulkKeyOperationResponse expected = new BulkKeyOperationResponse(BulkOperationType.DELETE, 3, 2L);

        BulkKeyOperationResponse actual = mapper.toBulkKeyOperationResponse(result);

        Assertions.assertThat(actual).usingRecursiveComparison().isEqualTo(expected);
    }

    @Test
    void givenNullBulkKeyOperationResult_whenToBulkKeyOperationResponse_thenReturnsNull() {
        Assertions.assertThat(mapper.toBulkKeyOperationResponse(null)).isNull();
    }
}
