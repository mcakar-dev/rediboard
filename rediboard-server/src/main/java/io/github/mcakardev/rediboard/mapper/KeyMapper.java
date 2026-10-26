package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.RedisHashKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.domain.RedisSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.dto.response.BulkKeyOperationResponse;
import io.github.mcakardev.rediboard.model.dto.response.CollectionMutationResponse;
import io.github.mcakardev.rediboard.model.dto.response.HashKeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeyScanResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeySummaryResponse;
import io.github.mcakardev.rediboard.model.dto.response.SetKeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.StringKeyDetailResponse;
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
        return toSetKeyDetailResponse((RedisSetKeyDetail) detail);
    }
}
