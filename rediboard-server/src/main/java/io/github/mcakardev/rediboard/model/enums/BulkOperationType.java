package io.github.mcakardev.rediboard.model.enums;

import java.util.Locale;
import org.apache.commons.lang3.StringUtils;

public enum BulkOperationType {
    DELETE,
    SET_TTL,
    REMOVE_TTL;

    private static final String BLANK_OPERATION_MESSAGE = "Bulk operation type must not be blank";
    private static final String UNSUPPORTED_OPERATION_TEMPLATE = "Unsupported bulk operation: %s";

    public static BulkOperationType fromValue(String rawOperation) {
        if (StringUtils.isBlank(rawOperation)) {
            throw new IllegalArgumentException(BLANK_OPERATION_MESSAGE);
        }
        String normalized = rawOperation.trim().toUpperCase(Locale.ROOT);
        for (BulkOperationType type : values()) {
            if (type.name().equals(normalized)) {
                return type;
            }
        }
        throw new IllegalArgumentException(UNSUPPORTED_OPERATION_TEMPLATE.formatted(rawOperation.trim()));
    }
}
