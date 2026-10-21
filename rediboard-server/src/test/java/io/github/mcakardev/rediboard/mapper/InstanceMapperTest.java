package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.ConnectionTestResult;
import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.dto.response.ConnectionTestResponse;
import io.github.mcakardev.rediboard.model.dto.response.InstanceSummaryResponse;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class InstanceMapperTest {

    private static final int DEFAULT_PORT = 6379;
    private static final long LATENCY_MS = 3L;
    private static final String REDIS_VERSION = "7.2.4";
    private static final int DEFAULT_DATABASES = 16;

    private final InstanceMapper mapper = new InstanceMapperImpl();

    @Test
    void givenDomainInstance_whenToResponse_thenAllFieldsMapped() {
        RedisInstance domain = new RedisInstance(
                "local-redis", "Local Redis", "localhost", DEFAULT_PORT, false, true, RedisMode.STANDALONE,
                ConnectionStatus.CONNECTED);

        InstanceSummaryResponse response = mapper.toResponse(domain);

        Assertions.assertThat(response)
                .usingRecursiveComparison()
                .isEqualTo(new InstanceSummaryResponse(
                        "local-redis", "Local Redis", "localhost", DEFAULT_PORT, ConnectionStatus.CONNECTED,
                        RedisMode.STANDALONE, true));
    }

    @Test
    void givenNullDomainInstance_whenToResponse_thenReturnsNull() {
        Assertions.assertThat(mapper.toResponse(null)).isNull();
    }

    @Test
    void givenConnectionTestResult_whenToTestResponse_thenAllFieldsMapped() {
        ConnectionTestResult result =
                new ConnectionTestResult(true, LATENCY_MS, REDIS_VERSION, RedisMode.STANDALONE, DEFAULT_DATABASES);

        ConnectionTestResponse response = mapper.toTestResponse(result);

        Assertions.assertThat(response)
                .usingRecursiveComparison()
                .isEqualTo(new ConnectionTestResponse(
                        true, LATENCY_MS, REDIS_VERSION, RedisMode.STANDALONE, DEFAULT_DATABASES));
    }

    @Test
    void givenNullConnectionTestResult_whenToTestResponse_thenReturnsNull() {
        Assertions.assertThat(mapper.toTestResponse(null)).isNull();
    }
}
