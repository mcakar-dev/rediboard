package io.github.mcakardev.rediboard.model.dto.response;

import java.util.List;

public record KeyScanResponse(
        String cursor,
        boolean hasMore,
        long totalEstimate,
        List<KeySummaryResponse> keys) {}
