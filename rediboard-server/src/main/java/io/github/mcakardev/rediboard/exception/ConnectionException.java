package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class ConnectionException extends RediBoardException {

    private static final String MESSAGE_TEMPLATE = "Cannot connect to Redis instance '%s': %s";

    public ConnectionException(String instanceId, String reason, Throwable cause) {
        super(
                ErrorCode.CONNECTION_FAILED,
                HttpStatus.SERVICE_UNAVAILABLE,
                MESSAGE_TEMPLATE.formatted(instanceId, reason),
                cause);
    }
}
