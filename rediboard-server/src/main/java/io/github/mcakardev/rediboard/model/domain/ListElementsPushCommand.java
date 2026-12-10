package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.ListPushPosition;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

public record ListElementsPushCommand(
        String key,
        ListPushPosition position,
        List<String> values) {

    public static final int MAX_BATCH_SIZE = 1_000;

    private static final String BLANK_KEY_MESSAGE = "Key name must not be blank";
    private static final String NULL_POSITION_MESSAGE = "List push position must not be null";
    private static final String EMPTY_VALUES_MESSAGE = "List values must not be empty";
    private static final String TOO_MANY_VALUES_TEMPLATE =
            "List push batch size must not exceed %d elements, got: %d";
    private static final String NULL_VALUE_ELEMENT_MESSAGE = "List element value must not be null";

    public ListElementsPushCommand {
        if (StringUtils.isBlank(key)) {
            throw new IllegalArgumentException(BLANK_KEY_MESSAGE);
        }
        if (position == null) {
            throw new IllegalArgumentException(NULL_POSITION_MESSAGE);
        }
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException(EMPTY_VALUES_MESSAGE);
        }
        if (values.size() > MAX_BATCH_SIZE) {
            throw new IllegalArgumentException(TOO_MANY_VALUES_TEMPLATE.formatted(MAX_BATCH_SIZE, values.size()));
        }
        for (String value : values) {
            if (value == null) {
                throw new IllegalArgumentException(NULL_VALUE_ELEMENT_MESSAGE);
            }
        }
        values = List.copyOf(values);
    }

    public static ListElementsPushCommand of(String key, String rawPosition, List<String> values) {
        return new ListElementsPushCommand(key, ListPushPosition.fromValue(rawPosition), values);
    }
}
