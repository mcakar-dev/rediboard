package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.dto.response.ErrorResponse;
import io.github.mcakardev.rediboard.model.enums.CliCommandRisk;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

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
    private static final String MALFORMED_INPUT_MESSAGE =
            "Malformed or missing request input";
    private static final String DEFAULT_VALIDATION_MESSAGE = "Validation failed";
    private static final String REDIBOARD_PACKAGE_PREFIX = "io.github.mcakardev.rediboard.";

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
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                ErrorCode.INVALID_REQUEST,
                resolveSafeBadRequestMessage(ex),
                null,
                request);
    }

    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<ErrorResponse> handleWebExchangeBindException(
            WebExchangeBindException ex, ServerHttpRequest request) {
        String message = resolveValidationMessage(ex);
        log.warn(INVALID_REQUEST_LOG_TEMPLATE, request.getPath().value(), message);
        return buildResponse(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_REQUEST, message, null, request);
    }

    @ExceptionHandler(ServerWebInputException.class)
    public ResponseEntity<ErrorResponse> handleServerWebInputException(
            ServerWebInputException ex, ServerHttpRequest request) {
        log.warn(INVALID_REQUEST_LOG_TEMPLATE, request.getPath().value(), ex.getReason());
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                ErrorCode.INVALID_REQUEST,
                MALFORMED_INPUT_MESSAGE,
                null,
                request);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatusException(
            ResponseStatusException ex, ServerHttpRequest request) {
        HttpStatus resolved = HttpStatus.resolve(ex.getStatusCode().value());
        HttpStatus status = resolved != null ? resolved : HttpStatus.BAD_REQUEST;
        log.warn(INVALID_REQUEST_LOG_TEMPLATE, request.getPath().value(), status.getReasonPhrase());
        return buildResponse(status, ErrorCode.INVALID_REQUEST, status.getReasonPhrase(), null, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedException(
            Exception ex, ServerHttpRequest request) {
        log.error(UNEXPECTED_ERROR_LOG_TEMPLATE, request.getPath().value(), ex.getMessage(), ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                ErrorCode.INTERNAL_ERROR,
                INTERNAL_ERROR_MESSAGE,
                null,
                request);
    }

    private static String resolveSafeBadRequestMessage(IllegalArgumentException ex) {
        String message = ex.getMessage();
        if (StringUtils.isBlank(message)) {
            return MALFORMED_INPUT_MESSAGE;
        }
        StackTraceElement[] frames = ex.getStackTrace();
        if (frames == null
                || frames.length == 0
                || !frames[0].getClassName().startsWith(REDIBOARD_PACKAGE_PREFIX)) {
            return MALFORMED_INPUT_MESSAGE;
        }
        return message;
    }

    private static String resolveValidationMessage(WebExchangeBindException ex) {
        FieldError fieldError = ex.getBindingResult().getFieldError();
        if (fieldError != null && StringUtils.isNotBlank(fieldError.getDefaultMessage())) {
            return fieldError.getDefaultMessage();
        }
        return DEFAULT_VALIDATION_MESSAGE;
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
