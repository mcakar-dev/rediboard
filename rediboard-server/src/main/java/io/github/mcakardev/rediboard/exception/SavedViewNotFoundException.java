package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class SavedViewNotFoundException extends RediBoardException {

    private static final String MESSAGE_TEMPLATE = "Saved view not found: %s";

    public SavedViewNotFoundException(String viewId) {
        super(ErrorCode.VIEW_NOT_FOUND, HttpStatus.NOT_FOUND, MESSAGE_TEMPLATE.formatted(viewId));
    }
}
