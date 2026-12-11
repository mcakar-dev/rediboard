package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class KeyAlreadyExistsException extends RediBoardException {

    private static final String MESSAGE_TEMPLATE = "Key already exists: %s";

    public KeyAlreadyExistsException(String key) {
        super(ErrorCode.KEY_ALREADY_EXISTS, HttpStatus.CONFLICT, MESSAGE_TEMPLATE.formatted(key));
    }
}
