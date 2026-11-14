package io.github.mcakardev.rediboard.model.domain;

import java.util.List;

public record CliResultValue(String type, Object value) {

    public static final String TYPE_STRING = "string";
    public static final String TYPE_INTEGER = "integer";
    public static final String TYPE_DOUBLE = "double";
    public static final String TYPE_ARRAY = "array";
    public static final String TYPE_NIL = "nil";
    public static final String TYPE_STATUS = "status";
    public static final String TYPE_ERROR = "error";

    public static CliResultValue ofString(String value) {
        return new CliResultValue(TYPE_STRING, value);
    }

    public static CliResultValue ofInteger(long value) {
        return new CliResultValue(TYPE_INTEGER, value);
    }

    public static CliResultValue ofDouble(double value) {
        return new CliResultValue(TYPE_DOUBLE, value);
    }

    public static CliResultValue ofArray(List<CliResultValue> elements) {
        return new CliResultValue(TYPE_ARRAY, elements == null ? List.of() : List.copyOf(elements));
    }

    public static CliResultValue ofNil() {
        return new CliResultValue(TYPE_NIL, null);
    }

    public static CliResultValue ofStatus(String status) {
        return new CliResultValue(TYPE_STATUS, status);
    }

    public static CliResultValue ofError(String errorMessage) {
        return new CliResultValue(TYPE_ERROR, errorMessage);
    }
}
