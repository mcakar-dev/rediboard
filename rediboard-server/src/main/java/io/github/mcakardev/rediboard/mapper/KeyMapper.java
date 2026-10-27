package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.RedisHashKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisKeyDetail;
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
import java.util.List;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface KeyMapper {

    KeySummaryResponse toKeySummaryResponse(RedisKeySummary summary);

    List<KeySummaryResponse> toKeySummaryResponseList(List<RedisKeySummary> summaries);

    KeyScanResponse toKeyScanResponse(KeyScanPage page);

    StringKeyDetailResponse toStringKeyDetailResponse(RedisStringKeyDetail detail);

    HashKeyDetailResponse toHashKeyDetailResponse(RedisHashKeyDetail detail);

    SetKeyDetailResponse toSetKeyDetailResponse(RedisSetKeyDetail detail);

    ListKeyDetailResponse toListKeyDetailResponse(RedisListKeyDetail detail);

    ScoredMemberResponse toScoredMemberResponse(ScoredMember member);

    List<ScoredMemberResponse> toScoredMemberResponseList(List<ScoredMember> members);

    ZSetKeyDetailResponse toZSetKeyDetailResponse(RedisZSetKeyDetail detail);

    StreamEntryResponse toStreamEntryResponse(StreamEntry entry);

    List<StreamEntryResponse> toStreamEntryResponseList(List<StreamEntry> entries);

    StreamKeyDetailResponse toStreamKeyDetailResponse(RedisStreamKeyDetail detail);

    StreamEntryCreatedResponse toStreamEntryCreatedResponse(StreamEntryCreatedResult result);

    CollectionMutationResponse toCollectionMutationResponse(CollectionMutationResult result);

    BulkKeyOperationResponse toBulkKeyOperationResponse(BulkKeyOperationResult result);

    default KeyDetailResponse toKeyDetailResponse(RedisKeyDetail detail) {
        if (detail == null) {
            return null;
        }
        if (detail instanceof RedisStringKeyDetail stringDetail) {
            return toStringKeyDetailResponse(stringDetail);
        }
        if (detail instanceof RedisHashKeyDetail hashDetail) {
            return toHashKeyDetailResponse(hashDetail);
        }
        if (detail instanceof RedisSetKeyDetail setDetail) {
            return toSetKeyDetailResponse(setDetail);
        }
        if (detail instanceof RedisListKeyDetail listDetail) {
            return toListKeyDetailResponse(listDetail);
        }
        if (detail instanceof RedisZSetKeyDetail zSetDetail) {
            return toZSetKeyDetailResponse(zSetDetail);
        }
        return toStreamKeyDetailResponse((RedisStreamKeyDetail) detail);
    }
}
