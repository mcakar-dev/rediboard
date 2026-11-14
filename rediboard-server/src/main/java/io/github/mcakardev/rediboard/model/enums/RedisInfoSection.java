package io.github.mcakardev.rediboard.model.enums;

import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;

@Getter
@RequiredArgsConstructor
public enum RedisInfoSection {
    ALL("all"),
    SERVER("server"),
    CLIENTS("clients"),
    MEMORY("memory"),
    STATS("stats"),
    KEYSPACE("keyspace");

    private static final String UNSUPPORTED_SECTION_PREFIX = "Unsupported Redis INFO section: ";

    private final String sectionName;

    public static RedisInfoSection fromValue(String rawSection) {
        if (StringUtils.isBlank(rawSection)) {
            return ALL;
        }
        String normalized = rawSection.trim().toLowerCase(Locale.ROOT);
        for (RedisInfoSection candidate : values()) {
            if (candidate.sectionName.equals(normalized)) {
                return candidate;
            }
        }
        throw new IllegalArgumentException(UNSUPPORTED_SECTION_PREFIX + rawSection);
    }
}
