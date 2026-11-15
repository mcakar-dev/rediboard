package io.github.mcakardev.rediboard.model.domain;

import java.util.List;

public sealed interface CliResultValue
        permits CliResultValue.CliString,
                CliResultValue.CliInteger,
                CliResultValue.CliDouble,
                CliResultValue.CliArray,
                CliResultValue.CliNil,
                CliResultValue.CliStatus,
                CliResultValue.CliError {

    String TYPE_STRING = "string";
    String TYPE_INTEGER = "integer";
    String TYPE_DOUBLE = "double";
    String TYPE_ARRAY = "array";
    String TYPE_NIL = "nil";
    String TYPE_STATUS = "status";
    String TYPE_ERROR = "error";

    String type();

    record CliString(String value) implements CliResultValue {
        @Override
        public String type() {
            return TYPE_STRING;
        }
    }

    record CliInteger(long value) implements CliResultValue {
        @Override
        public String type() {
            return TYPE_INTEGER;
        }
    }

    record CliDouble(double value) implements CliResultValue {
        @Override
        public String type() {
            return TYPE_DOUBLE;
        }
    }

    record CliArray(List<CliResultValue> elements) implements CliResultValue {
        public CliArray {
            elements = elements == null ? List.of() : List.copyOf(elements);
        }

        @Override
        public String type() {
            return TYPE_ARRAY;
        }
    }

    record CliNil() implements CliResultValue {
        private static final CliNil INSTANCE = new CliNil();

        @Override
        public String type() {
            return TYPE_NIL;
        }
    }

    record CliStatus(String value) implements CliResultValue {
        @Override
        public String type() {
            return TYPE_STATUS;
        }
    }

    record CliError(String value) implements CliResultValue {
        @Override
        public String type() {
            return TYPE_ERROR;
        }
    }

    static CliString ofString(String value) {
        return new CliString(value);
    }

    static CliInteger ofInteger(long value) {
        return new CliInteger(value);
    }

    static CliDouble ofDouble(double value) {
        return new CliDouble(value);
    }

    static CliArray ofArray(List<CliResultValue> elements) {
        return new CliArray(elements);
    }

    static CliNil ofNil() {
        return CliNil.INSTANCE;
    }

    static CliStatus ofStatus(String status) {
        return new CliStatus(status);
    }

    static CliError ofError(String errorMessage) {
        return new CliError(errorMessage);
    }
}
