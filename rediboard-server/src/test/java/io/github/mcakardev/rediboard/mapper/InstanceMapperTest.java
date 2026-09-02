package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.RedisInstance;
import io.github.mcakardev.rediboard.model.dto.response.InstanceSummaryResponse;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class InstanceMapperTest {

    private final InstanceMapper mapper = new InstanceMapperImpl();

    @Test
    void givenDomainInstance_whenToResponse_thenAllFieldsMapped() {
        RedisInstance domain = new RedisInstance(
                "local-redis", "Local Redis", "localhost", 6379, false, true, RedisMode.STANDALONE,
                ConnectionStatus.CONNECTED);

        InstanceSummaryResponse response = mapper.toResponse(domain);

        Assertions.assertThat(response)
                .isEqualTo(new InstanceSummaryResponse(
                        "local-redis", "Local Redis", "localhost", 6379, ConnectionStatus.CONNECTED,
                        RedisMode.STANDALONE, true));
    }

    @Test
    void givenNullDomainInstance_whenToResponse_thenReturnsNull() {
        Assertions.assertThat(mapper.toResponse(null)).isNull();
    }
}
