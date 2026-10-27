package io.github.mcakardev.rediboard.model.enums;

import java.util.Locale;
import org.apache.commons.lang3.StringUtils;

public enum ListPushPosition {
    HEAD,
    TAIL;

    private static final String BLANK_POSITION_MESSAGE = "List push position must not be blank";
    private static final String UNSUPPORTED_POSITION_TEMPLATE = "Unsupported list push position: %s";

    public static ListPushPosition fromValue(String rawPosition) {
        if (StringUtils.isBlank(rawPosition)) {
            throw new IllegalArgumentException(BLANK_POSITION_MESSAGE);
        }
        String normalized = rawPosition.trim().toUpperCase(Locale.ROOT);
        for (ListPushPosition position : values()) {
            if (position.name().equals(normalized)) {
                return position;
            }
        }
        throw new IllegalArgumentException(UNSUPPORTED_POSITION_TEMPLATE.formatted(rawPosition.trim()));
    }
}
