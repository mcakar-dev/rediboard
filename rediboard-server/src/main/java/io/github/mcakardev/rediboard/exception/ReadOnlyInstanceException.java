package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class ReadOnlyInstanceException extends RediBoardException {

    private static final String MESSAGE_TEMPLATE =
            "Write operation blocked: Redis instance '%s' is configured as read-only";

    public ReadOnlyInstanceException(String instanceId) {
        super(ErrorCode.BLOCKED_COMMAND, HttpStatus.FORBIDDEN, MESSAGE_TEMPLATE.formatted(instanceId));
    }
}
