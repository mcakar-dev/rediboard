package io.github.mcakardev.rediboard.config;

import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

@Slf4j
final class CorsOriginNormalizer {

    private static final String ALL_WILDCARD = "*";

    private CorsOriginNormalizer() {}

    static List<String> normalize(String[] rawOrigins, boolean rejectWildcard) {
        if (rawOrigins == null || rawOrigins.length == 0) {
            return List.of();
        }
        List<String> normalized = new ArrayList<>(rawOrigins.length);
        for (String origin : rawOrigins) {
            if (StringUtils.isBlank(origin)) {
                continue;
            }
            String trimmed = origin.trim();
            if (rejectWildcard && ALL_WILDCARD.equals(trimmed)) {
                log.warn("Ignoring wildcard '*' in WebSocket allowed origins to prevent cross-site hijacking");
                continue;
            }
            normalized.add(trimmed);
        }
        return List.copyOf(normalized);
    }
}
