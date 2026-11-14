package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.enums.RedisInfoSection;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class LettuceReactiveRedisMonitorClientTest {

    private static final String INSTANCE_NAME = "Local Redis";
    private static final String HOST = "localhost";
    private static final int PORT = 6379;
    private static final int DATABASE_ZERO = 0;
    private static final String RAW_ALL_INFO = "# Server\r\nredis_version:7.2.4\r\n";
    private static final String RAW_MEMORY_INFO = "# Memory\r\nused_memory:1048576\r\n";

    @Mock
    private RedisConnectionManager connectionManager;

    @Mock
    private RedisReactiveCommands<String, String> commands;

    @InjectMocks
    private LettuceReactiveRedisMonitorClient monitorClient;

    private static ConnectionTarget createTarget() {
        return new ConnectionTarget(INSTANCE_NAME, HOST, PORT, null, StringUtils.EMPTY, DATABASE_ZERO, false);
    }

    @Test
    void givenAllSection_whenFetchInfo_thenCallsZeroArgInfoCommand() {
        ConnectionTarget target = createTarget();
        ConnectionTarget expectedTarget = createTarget();

        Mockito.doReturn(Mono.just(commands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(RAW_ALL_INFO)).when(commands).info();

        StepVerifier.create(monitorClient.fetchInfo(target, RedisInfoSection.ALL))
                .expectNext(RAW_ALL_INFO)
                .verifyComplete();

        ArgumentCaptor<ConnectionTarget> targetCaptor = ArgumentCaptor.forClass(ConnectionTarget.class);
        Mockito.verify(connectionManager).getConnection(targetCaptor.capture());
        Assertions.assertThat(targetCaptor.getValue()).usingRecursiveComparison().isEqualTo(expectedTarget);
        Mockito.verify(commands).info();
    }

    @Test
    void givenSpecificSection_whenFetchInfo_thenCallsSectionInfoCommandAndDefaultsEmptyToEmptyString() {
        ConnectionTarget target = createTarget();

        Mockito.doReturn(Mono.just(commands))
                .when(connectionManager)
                .getConnection(Mockito.any(ConnectionTarget.class));
        Mockito.doReturn(Mono.just(RAW_MEMORY_INFO)).when(commands).info(Mockito.anyString());

        StepVerifier.create(monitorClient.fetchInfo(target, RedisInfoSection.MEMORY))
                .expectNext(RAW_MEMORY_INFO)
                .verifyComplete();

        ArgumentCaptor<String> sectionCaptor = ArgumentCaptor.forClass(String.class);
        Mockito.verify(commands).info(sectionCaptor.capture());
        Assertions.assertThat(sectionCaptor.getValue()).isEqualTo("memory");

        Mockito.doReturn(Mono.empty()).when(commands).info();
        StepVerifier.create(monitorClient.fetchInfo(target, null))
                .expectNext(StringUtils.EMPTY)
                .verifyComplete();

        Assertions.assertThatThrownBy(() -> monitorClient.fetchInfo(null, RedisInfoSection.ALL))
                .isInstanceOf(NullPointerException.class);
    }
}
