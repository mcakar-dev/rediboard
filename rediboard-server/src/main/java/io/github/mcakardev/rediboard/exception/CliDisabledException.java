package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class CliDisabledException extends RediBoardException {

    private static final String DISABLED_MESSAGE =
            "CLI console is disabled by server configuration.";

    public CliDisabledException() {
        super(ErrorCode.CLI_DISABLED, HttpStatus.FORBIDDEN, DISABLED_MESSAGE);
    }
}
