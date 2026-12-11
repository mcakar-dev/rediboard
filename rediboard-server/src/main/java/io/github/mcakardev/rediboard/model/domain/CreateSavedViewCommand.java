package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

public record CreateSavedViewCommand(
        String name,
        String instanceId,
        int database,
        String pattern,
        String excludePattern,
        RedisDataType type,
        List<String> columns) {

    public static final int DEFAULT_DATABASE = 0;
    public static final int MIN_DATABASE = 0;
    public static final int MAX_DATABASE = 15;
    public static final int MAX_NAME_LENGTH = 255;
    public static final int MAX_INSTANCE_ID_LENGTH = 128;
    public static final int MAX_PATTERN_LENGTH = 512;
    public static final int MAX_COLUMNS_CSV_LENGTH = 512;
    public static final String COLUMNS_DELIMITER = ",";
    public static final List<String> DEFAULT_COLUMNS = List.of("key", "type", "ttl", "size");

    private static final String BLANK_NAME_MESSAGE = "Saved view name must not be blank";
    private static final String BLANK_INSTANCE_ID_MESSAGE = "Saved view instanceId must not be blank";
    private static final String INVALID_DATABASE_TEMPLATE =
            "Saved view database must be between %d and %d, got: %d";
    private static final String INVALID_LENGTH_TEMPLATE =
            "Saved view %s must not exceed %d characters";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_INSTANCE_ID = "instanceId";
    private static final String FIELD_PATTERN = "pattern";
    private static final String FIELD_EXCLUDE_PATTERN = "excludePattern";
    private static final String FIELD_COLUMNS = "columns";
    private static final String UNSUPPORTED_TYPE_TEMPLATE =
            "Unsupported Redis data type filter: %s";
    private static final String COLUMN_COMMA_MESSAGE =
            "Saved view column names must not contain commas";

    public CreateSavedViewCommand {
        if (StringUtils.isBlank(name)) {
            throw new IllegalArgumentException(BLANK_NAME_MESSAGE);
        }
        if (StringUtils.isBlank(instanceId)) {
            throw new IllegalArgumentException(BLANK_INSTANCE_ID_MESSAGE);
        }
        if (database < MIN_DATABASE || database > MAX_DATABASE) {
            throw new IllegalArgumentException(
                    INVALID_DATABASE_TEMPLATE.formatted(MIN_DATABASE, MAX_DATABASE, database));
        }
        if (type != null && !type.isFilterable()) {
            throw new IllegalArgumentException(UNSUPPORTED_TYPE_TEMPLATE.formatted(type.value()));
        }
        name = name.trim();
        instanceId = instanceId.trim();
        pattern = StringUtils.isBlank(pattern) ? KeyScanQuery.DEFAULT_PATTERN : pattern.trim();
        excludePattern = StringUtils.isBlank(excludePattern) ? null : excludePattern.trim();
        columns = normalizeColumns(columns);
        validateMaxLength(name, FIELD_NAME, MAX_NAME_LENGTH);
        validateMaxLength(instanceId, FIELD_INSTANCE_ID, MAX_INSTANCE_ID_LENGTH);
        validateMaxLength(pattern, FIELD_PATTERN, MAX_PATTERN_LENGTH);
        validateMaxLength(excludePattern, FIELD_EXCLUDE_PATTERN, MAX_PATTERN_LENGTH);
        validateMaxLength(String.join(COLUMNS_DELIMITER, columns), FIELD_COLUMNS, MAX_COLUMNS_CSV_LENGTH);
    }

    public static CreateSavedViewCommand of(
            String name,
            String instanceId,
            Integer database,
            String pattern,
            String excludePattern,
            String rawType,
            List<String> columns) {
        int resolvedDatabase = database != null ? database : DEFAULT_DATABASE;
        return new CreateSavedViewCommand(
                name,
                instanceId,
                resolvedDatabase,
                pattern,
                excludePattern,
                RedisDataType.parseFilterType(rawType),
                columns);
    }

    private static void validateMaxLength(String value, String fieldName, int maxLength) {
        if (value != null && value.length() > maxLength) {
            throw new IllegalArgumentException(INVALID_LENGTH_TEMPLATE.formatted(fieldName, maxLength));
        }
    }

    private static List<String> normalizeColumns(List<String> rawColumns) {
        if (rawColumns == null || rawColumns.isEmpty()) {
            return DEFAULT_COLUMNS;
        }
        List<String> sanitized = rawColumns.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .peek(CreateSavedViewCommand::validateColumnName)
                .distinct()
                .toList();
        return sanitized.isEmpty() ? DEFAULT_COLUMNS : sanitized;
    }

    private static void validateColumnName(String column) {
        if (column.contains(COLUMNS_DELIMITER)) {
            throw new IllegalArgumentException(COLUMN_COMMA_MESSAGE);
        }
    }
}
