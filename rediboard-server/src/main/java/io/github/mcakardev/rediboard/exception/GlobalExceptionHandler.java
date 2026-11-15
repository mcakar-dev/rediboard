package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.dto.response.ErrorResponse;
import io.github.mcakardev.rediboard.model.enums.CliCommandRisk;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String SERVER_ERROR_LOG_TEMPLATE =
            "RediBoard infrastructure failure on {}: {}";
    private static final String CLIENT_ERROR_LOG_TEMPLATE =
            "RediBoard client error on {}: {}";
    private static final String INVALID_REQUEST_LOG_TEMPLATE =
            "Invalid request on {}: {}";
    private static final String UNEXPECTED_ERROR_LOG_TEMPLATE =
            "Unhandled RediBoard server failure on {}: {}";
    private static final String INTERNAL_ERROR_MESSAGE =
            "An unexpected internal error occurred";

    @ExceptionHandler(RediBoardException.class)
    public ResponseEntity<ErrorResponse> handleRediBoardException(
            RediBoardException ex, ServerHttpRequest request) {
        if (ex.getHttpStatus().is5xxServerError()) {
            log.error(SERVER_ERROR_LOG_TEMPLATE, request.getPath().value(), ex.getMessage(), ex);
        } else {
            log.warn(CLIENT_ERROR_LOG_TEMPLATE, request.getPath().value(), ex.getMessage());
        }
        CliCommandRisk commandRisk =
                ex instanceof DangerousCommandException dangerous ? dangerous.getCommandRisk() : null;
        return buildResponse(ex.getHttpStatus(), ex.getErrorCode(), ex.getMessage(), commandRisk, request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(
            IllegalArgumentException ex, ServerHttpRequest request) {
        log.warn(INVALID_REQUEST_LOG_TEMPLATE, request.getPath().value(), ex.getMessage());
        return buildResponse(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_REQUEST, ex.getMessage(), null, request);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedException(
            RuntimeException ex, ServerHttpRequest request) {
        log.error(UNEXPECTED_ERROR_LOG_TEMPLATE, request.getPath().value(), ex.getMessage(), ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                ErrorCode.INTERNAL_ERROR,
                INTERNAL_ERROR_MESSAGE,
                null,
                request);
    }

    private static ResponseEntity<ErrorResponse> buildResponse(
            HttpStatus status,
            ErrorCode errorCode,
            String message,
            CliCommandRisk commandRisk,
            ServerHttpRequest request) {
        ErrorResponse body = new ErrorResponse(
                errorCode.name(),
                message,
                Instant.now(),
                request.getPath().value(),
                commandRisk);
        return ResponseEntity.status(status).body(body);
    }
}
