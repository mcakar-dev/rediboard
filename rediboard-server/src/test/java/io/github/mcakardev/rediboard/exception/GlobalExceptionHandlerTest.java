package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.dto.response.ErrorResponse;
import io.github.mcakardev.rediboard.model.enums.CliCommandRisk;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import java.io.IOException;
import java.net.URI;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

class GlobalExceptionHandlerTest {

    private static final String TEST_PATH = "/api/instances/local-redis/test";
    private static final String INSTANCE_ID = "local-redis";
    private static final String CONNECTION_REASON = "Connection refused";
    private static final String INVALID_DB_MESSAGE = "Database index must be between 0 and 15";
    private static final String EXPECTED_NOT_FOUND_MESSAGE = "Redis instance not found: local-redis";
    private static final String EXPECTED_CONNECTION_FAILED_MESSAGE =
            "Cannot connect to Redis instance 'local-redis': Connection refused";
    private static final String EXPECTED_INTERNAL_ERROR_MESSAGE = "An unexpected internal error occurred";
    private static final String UNEXPECTED_FAILURE_MESSAGE = "Unexpected runtime failure";

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void givenInstanceNotFoundException_whenHandled_thenReturnsNotFoundErrorResponse() {
        InstanceNotFoundException exception = new InstanceNotFoundException(INSTANCE_ID);
        MockServerHttpRequest request = MockServerHttpRequest.post(TEST_PATH).build();

        ResponseEntity<ErrorResponse> response = handler.handleRediBoardException(exception, request);

        Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        Assertions.assertThat(response.getBody()).isNotNull();
        Assertions.assertThat(response.getBody().error()).isEqualTo(ErrorCode.INSTANCE_NOT_FOUND.name());
        Assertions.assertThat(response.getBody().message()).isEqualTo(EXPECTED_NOT_FOUND_MESSAGE);
        Assertions.assertThat(response.getBody().path()).isEqualTo(TEST_PATH);
        Assertions.assertThat(response.getBody().timestamp()).isNotNull();
    }

    @Test
    void givenConnectionException_whenHandled_thenReturnsServiceUnavailableErrorResponse() {
        IllegalStateException cause = new IllegalStateException(CONNECTION_REASON);
        ConnectionException exception = new ConnectionException(INSTANCE_ID, CONNECTION_REASON, cause);
        MockServerHttpRequest request = MockServerHttpRequest.post(TEST_PATH).build();

        ResponseEntity<ErrorResponse> response = handler.handleRediBoardException(exception, request);

        Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        Assertions.assertThat(response.getBody()).isNotNull();
        Assertions.assertThat(response.getBody().error()).isEqualTo(ErrorCode.CONNECTION_FAILED.name());
        Assertions.assertThat(response.getBody().message()).isEqualTo(EXPECTED_CONNECTION_FAILED_MESSAGE);
        Assertions.assertThat(response.getBody().path()).isEqualTo(TEST_PATH);
        Assertions.assertThat(response.getBody().timestamp()).isNotNull();
        Assertions.assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void givenIllegalArgumentException_whenHandled_thenSanitizesBlankAndExternalMessages() {
        IllegalArgumentException domainException = new IllegalArgumentException(INVALID_DB_MESSAGE);
        MockServerHttpRequest request = MockServerHttpRequest.get(TEST_PATH).build();

        ResponseEntity<ErrorResponse> domainResponse = handler.handleIllegalArgumentException(domainException, request);

        Assertions.assertThat(domainResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Assertions.assertThat(domainResponse.getBody()).isNotNull();
        Assertions.assertThat(domainResponse.getBody().error()).isEqualTo(ErrorCode.INVALID_REQUEST.name());
        Assertions.assertThat(domainResponse.getBody().message()).isEqualTo(INVALID_DB_MESSAGE);
        Assertions.assertThat(domainResponse.getBody().path()).isEqualTo(TEST_PATH);
        Assertions.assertThat(domainResponse.getBody().timestamp()).isNotNull();

        IllegalArgumentException blankException = new IllegalArgumentException("   ");
        ResponseEntity<ErrorResponse> blankResponse = handler.handleIllegalArgumentException(blankException, request);
        Assertions.assertThat(blankResponse.getBody()).isNotNull();
        Assertions.assertThat(blankResponse.getBody().message()).isEqualTo("Malformed or missing request input");

        IllegalArgumentException emptyStackException = new IllegalArgumentException(INVALID_DB_MESSAGE);
        emptyStackException.setStackTrace(new StackTraceElement[0]);
        ResponseEntity<ErrorResponse> emptyStackResponse =
                handler.handleIllegalArgumentException(emptyStackException, request);
        Assertions.assertThat(emptyStackResponse.getBody()).isNotNull();
        Assertions.assertThat(emptyStackResponse.getBody().message()).isEqualTo("Malformed or missing request input");

        IllegalArgumentException externalException = Assertions.catchThrowableOfType(
                IllegalArgumentException.class, () -> URI.create("ht tp://invalid uri"));
        ResponseEntity<ErrorResponse> externalResponse =
                handler.handleIllegalArgumentException(externalException, request);
        Assertions.assertThat(externalResponse.getBody()).isNotNull();
        Assertions.assertThat(externalResponse.getBody().message()).isEqualTo("Malformed or missing request input");
    }

    @Test
    void givenKeyNotFoundException_whenHandled_thenReturnsNotFoundErrorResponse() {
        KeyNotFoundException exception = new KeyNotFoundException("session:missing");
        MockServerHttpRequest request = MockServerHttpRequest.get(TEST_PATH).build();

        ResponseEntity<ErrorResponse> response = handler.handleRediBoardException(exception, request);

        Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        Assertions.assertThat(response.getBody()).isNotNull();
        Assertions.assertThat(response.getBody().error()).isEqualTo(ErrorCode.KEY_NOT_FOUND.name());
        Assertions.assertThat(response.getBody().message()).isEqualTo("Key not found: session:missing");
    }

    @Test
    void givenReadOnlyInstanceException_whenHandled_thenReturnsForbiddenErrorResponse() {
        ReadOnlyInstanceException exception = new ReadOnlyInstanceException(INSTANCE_ID);
        MockServerHttpRequest request = MockServerHttpRequest.post(TEST_PATH).build();

        ResponseEntity<ErrorResponse> response = handler.handleRediBoardException(exception, request);

        Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        Assertions.assertThat(response.getBody()).isNotNull();
        Assertions.assertThat(response.getBody().error()).isEqualTo(ErrorCode.BLOCKED_COMMAND.name());
        Assertions.assertThat(response.getBody().commandRisk()).isNull();
        Assertions.assertThat(response.getBody().message())
                .isEqualTo("Write operation blocked: Redis instance 'local-redis' is configured as read-only");
    }

    @Test
    void givenDangerousWarningException_whenHandled_thenIncludesCommandRiskInErrorResponse() {
        DangerousCommandException exception =
                new DangerousCommandException("Confirm KEYS execution", CliCommandRisk.KEYS);
        MockServerHttpRequest request = MockServerHttpRequest.post(TEST_PATH).build();

        ResponseEntity<ErrorResponse> response = handler.handleRediBoardException(exception, request);

        Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        Assertions.assertThat(response.getBody()).isNotNull();
        Assertions.assertThat(response.getBody().error()).isEqualTo(ErrorCode.BLOCKED_COMMAND.name());
        Assertions.assertThat(response.getBody().commandRisk()).isEqualTo(CliCommandRisk.KEYS);
    }

    @Test
    void givenUnexpectedRuntimeOrCheckedException_whenHandled_thenReturnsInternalServerErrorResponse() {
        IllegalStateException runtimeException = new IllegalStateException(UNEXPECTED_FAILURE_MESSAGE);
        MockServerHttpRequest request = MockServerHttpRequest.post(TEST_PATH).build();

        ResponseEntity<ErrorResponse> runtimeResponse = handler.handleUnexpectedException(runtimeException, request);

        Assertions.assertThat(runtimeResponse.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        Assertions.assertThat(runtimeResponse.getBody()).isNotNull();
        Assertions.assertThat(runtimeResponse.getBody().error()).isEqualTo(ErrorCode.INTERNAL_ERROR.name());
        Assertions.assertThat(runtimeResponse.getBody().message()).isEqualTo(EXPECTED_INTERNAL_ERROR_MESSAGE);
        Assertions.assertThat(runtimeResponse.getBody().path()).isEqualTo(TEST_PATH);
        Assertions.assertThat(runtimeResponse.getBody().timestamp()).isNotNull();

        IOException checkedException = new IOException("Sensitive OS file error");
        ResponseEntity<ErrorResponse> checkedResponse = handler.handleUnexpectedException(checkedException, request);
        Assertions.assertThat(checkedResponse.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        Assertions.assertThat(checkedResponse.getBody()).isNotNull();
        Assertions.assertThat(checkedResponse.getBody().message()).isEqualTo(EXPECTED_INTERNAL_ERROR_MESSAGE);
    }

    @Test
    void givenWebFluxInputBindAndStatusExceptions_whenHandled_thenReturnsExpected4xxResponses()
            throws NoSuchMethodException {
        ServerHttpRequest request = MockServerHttpRequest.post(TEST_PATH).build();

        BeanPropertyBindingResult bindingWithError = new BeanPropertyBindingResult(new Object(), "req");
        bindingWithError.addError(new FieldError("req", "command", "CLI command must not be blank"));
        MethodParameter dummyParam = new MethodParameter(
                GlobalExceptionHandlerTest.class.getDeclaredMethod("dummyTarget", String.class), 0);
        WebExchangeBindException bindWithFieldError = new WebExchangeBindException(dummyParam, bindingWithError);

        ResponseEntity<ErrorResponse> fieldBindResponse =
                handler.handleWebExchangeBindException(bindWithFieldError, request);
        Assertions.assertThat(fieldBindResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Assertions.assertThat(fieldBindResponse.getBody()).isNotNull();
        Assertions.assertThat(fieldBindResponse.getBody().message()).isEqualTo("CLI command must not be blank");

        BeanPropertyBindingResult emptyBinding = new BeanPropertyBindingResult(new Object(), "req");
        WebExchangeBindException bindWithoutError = new WebExchangeBindException(dummyParam, emptyBinding);
        ResponseEntity<ErrorResponse> fallbackBindResponse =
                handler.handleWebExchangeBindException(bindWithoutError, request);
        Assertions.assertThat(fallbackBindResponse.getBody()).isNotNull();
        Assertions.assertThat(fallbackBindResponse.getBody().message()).isEqualTo("Validation failed");

        BeanPropertyBindingResult blankMessageBinding = new BeanPropertyBindingResult(new Object(), "req");
        blankMessageBinding.addError(new FieldError("req", "command", " "));
        WebExchangeBindException bindWithBlankMessage =
                new WebExchangeBindException(dummyParam, blankMessageBinding);
        ResponseEntity<ErrorResponse> blankMessageBindResponse =
                handler.handleWebExchangeBindException(bindWithBlankMessage, request);
        Assertions.assertThat(blankMessageBindResponse.getBody()).isNotNull();
        Assertions.assertThat(blankMessageBindResponse.getBody().message()).isEqualTo("Validation failed");

        ServerWebInputException inputEx = new ServerWebInputException("Failed to read HTTP message");
        ResponseEntity<ErrorResponse> inputResponse = handler.handleServerWebInputException(inputEx, request);
        Assertions.assertThat(inputResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Assertions.assertThat(inputResponse.getBody()).isNotNull();
        Assertions.assertThat(inputResponse.getBody().error()).isEqualTo(ErrorCode.INVALID_REQUEST.name());
        Assertions.assertThat(inputResponse.getBody().message()).isEqualTo("Malformed or missing request input");

        ResponseStatusException notFoundEx = new ResponseStatusException(HttpStatus.NOT_FOUND, "No static resource");
        ResponseEntity<ErrorResponse> notFoundResponse =
                handler.handleResponseStatusException(notFoundEx, request);
        Assertions.assertThat(notFoundResponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        Assertions.assertThat(notFoundResponse.getBody()).isNotNull();
        Assertions.assertThat(notFoundResponse.getBody().message()).isEqualTo("Not Found");

        ResponseStatusException customStatusEx = Mockito.mock(ResponseStatusException.class);
        Mockito.doReturn(HttpStatusCode.valueOf(499)).when(customStatusEx).getStatusCode();
        ResponseEntity<ErrorResponse> customStatusResponse =
                handler.handleResponseStatusException(customStatusEx, request);
        Assertions.assertThat(customStatusResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @SuppressWarnings("unused")
    private static void dummyTarget(String value) {
    }
}
