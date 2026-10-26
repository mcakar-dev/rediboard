package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.dto.response.BulkKeyOperationResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeyScanResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeySummaryResponse;
import io.github.mcakardev.rediboard.model.dto.response.StringKeyDetailResponse;
import java.util.List;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface KeyMapper {

    KeySummaryResponse toKeySummaryResponse(RedisKeySummary summary);

    List<KeySummaryResponse> toKeySummaryResponseList(List<RedisKeySummary> summaries);

    KeyScanResponse toKeyScanResponse(KeyScanPage page);

    StringKeyDetailResponse toStringKeyDetailResponse(RedisStringKeyDetail detail);

    BulkKeyOperationResponse toBulkKeyOperationResponse(BulkKeyOperationResult result);
}
