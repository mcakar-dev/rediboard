package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.BulkOperationType;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

public record BulkKeyOperationCommand(
        BulkOperationType operation,
        List<String> keys,
        Long ttl) {

    public static final int MAX_BULK_KEYS = 1_000;

    private static final String OPERATION_NULL_MESSAGE = "operation must not be null";
    private static final String KEYS_EMPTY_MESSAGE = "Bulk operation requires at least one non-blank key";
    private static final String EXCEEDED_MAX_KEYS_TEMPLATE =
            "Bulk operation exceeds maximum permitted key limit of %d keys, got: %d";
    private static final String TTL_REQUIRED_MESSAGE =
            "SET_TTL bulk operation requires a positive ttl (in seconds)";

    public BulkKeyOperationCommand {
        if (operation == null) {
            throw new IllegalArgumentException(OPERATION_NULL_MESSAGE);
        }
        List<String> sanitizedKeys = sanitizeKeys(keys);
        if (sanitizedKeys.isEmpty()) {
            throw new IllegalArgumentException(KEYS_EMPTY_MESSAGE);
        }
        if (sanitizedKeys.size() > MAX_BULK_KEYS) {
            throw new IllegalArgumentException(
                    EXCEEDED_MAX_KEYS_TEMPLATE.formatted(MAX_BULK_KEYS, sanitizedKeys.size()));
        }
        if (operation == BulkOperationType.SET_TTL && (ttl == null || ttl <= 0L)) {
            throw new IllegalArgumentException(TTL_REQUIRED_MESSAGE);
        }
        keys = List.copyOf(sanitizedKeys);
    }

    public static BulkKeyOperationCommand of(String rawOperation, List<String> keys, Long ttl) {
        return new BulkKeyOperationCommand(BulkOperationType.fromValue(rawOperation), keys, ttl);
    }

    private static List<String> sanitizeKeys(List<String> rawKeys) {
        if (rawKeys == null || rawKeys.isEmpty()) {
            return List.of();
        }
        Set<String> deduplicated = new LinkedHashSet<>();
        for (String key : rawKeys) {
            if (StringUtils.isNotBlank(key)) {
                deduplicated.add(key);
            }
        }
        return new ArrayList<>(deduplicated);
    }
}
