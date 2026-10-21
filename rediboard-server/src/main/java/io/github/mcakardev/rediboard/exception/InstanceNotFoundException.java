package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class InstanceNotFoundException extends RediBoardException {

    private static final String MESSAGE_TEMPLATE = "Redis instance not found: %s";

    public InstanceNotFoundException(String instanceId) {
        super(ErrorCode.INSTANCE_NOT_FOUND, HttpStatus.NOT_FOUND, MESSAGE_TEMPLATE.formatted(instanceId));
    }
}
