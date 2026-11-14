package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class DangerousCommandException extends RediBoardException {

    public DangerousCommandException(String message) {
        super(ErrorCode.BLOCKED_COMMAND, HttpStatus.FORBIDDEN, message);
    }
}
