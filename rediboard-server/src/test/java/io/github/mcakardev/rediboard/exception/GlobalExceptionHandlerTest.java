package io.github.mcakardev.rediboard.exception;

import io.github.mcakardev.rediboard.model.dto.response.ErrorResponse;
import io.github.mcakardev.rediboard.model.enums.CliCommandRisk;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;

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
    void givenIllegalArgumentException_whenHandled_thenReturnsBadRequestErrorResponse() {
        IllegalArgumentException exception = new IllegalArgumentException(INVALID_DB_MESSAGE);
        MockServerHttpRequest request = MockServerHttpRequest.get(TEST_PATH).build();

        ResponseEntity<ErrorResponse> response = handler.handleIllegalArgumentException(exception, request);

        Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Assertions.assertThat(response.getBody()).isNotNull();
        Assertions.assertThat(response.getBody().error()).isEqualTo(ErrorCode.INVALID_REQUEST.name());
        Assertions.assertThat(response.getBody().message()).isEqualTo(INVALID_DB_MESSAGE);
        Assertions.assertThat(response.getBody().path()).isEqualTo(TEST_PATH);
        Assertions.assertThat(response.getBody().timestamp()).isNotNull();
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
    void givenUnexpectedRuntimeException_whenHandled_thenReturnsInternalServerErrorResponse() {
        IllegalStateException exception = new IllegalStateException(UNEXPECTED_FAILURE_MESSAGE);
        MockServerHttpRequest request = MockServerHttpRequest.post(TEST_PATH).build();

        ResponseEntity<ErrorResponse> response = handler.handleUnexpectedException(exception, request);

        Assertions.assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        Assertions.assertThat(response.getBody()).isNotNull();
        Assertions.assertThat(response.getBody().error()).isEqualTo(ErrorCode.INTERNAL_ERROR.name());
        Assertions.assertThat(response.getBody().message()).isEqualTo(EXPECTED_INTERNAL_ERROR_MESSAGE);
        Assertions.assertThat(response.getBody().path()).isEqualTo(TEST_PATH);
        Assertions.assertThat(response.getBody().timestamp()).isNotNull();
    }
}
