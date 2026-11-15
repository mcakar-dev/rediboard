package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.enums.CliCommandRisk;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class DangerousCommandException extends RediBoardException {

    private final CliCommandRisk commandRisk;

    public DangerousCommandException(String message) {
        this(message, null);
    }

    public DangerousCommandException(String message, CliCommandRisk commandRisk) {
        super(ErrorCode.BLOCKED_COMMAND, HttpStatus.FORBIDDEN, message);
        this.commandRisk = commandRisk;
    }
}
