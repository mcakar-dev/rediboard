package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class KeyNotFoundException extends RediBoardException {

    private static final String MESSAGE_TEMPLATE = "Key not found: %s";

    public KeyNotFoundException(String key) {
        super(ErrorCode.KEY_NOT_FOUND, HttpStatus.NOT_FOUND, MESSAGE_TEMPLATE.formatted(key));
    }
}
