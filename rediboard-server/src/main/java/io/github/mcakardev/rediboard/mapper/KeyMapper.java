package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.dto.response.KeyScanResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeySummaryResponse;
import java.util.List;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface KeyMapper {

    KeySummaryResponse toKeySummaryResponse(RedisKeySummary summary);

    List<KeySummaryResponse> toKeySummaryResponseList(List<RedisKeySummary> summaries);

    KeyScanResponse toKeyScanResponse(KeyScanPage page);
}
