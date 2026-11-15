package io.github.mcakardev.rediboard.util;

import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.exception.DangerousCommandException;
import io.github.mcakardev.rediboard.mapper.CliMapper;
import io.github.mcakardev.rediboard.model.domain.CliCommandCatalog;
import io.github.mcakardev.rediboard.model.domain.CliExecutionResult;
import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import io.github.mcakardev.rediboard.model.dto.response.CliCommandResponse;
import io.github.mcakardev.rediboard.model.dto.response.CliResultResponse;
import io.github.mcakardev.rediboard.model.enums.CliCommandRisk;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;

class CliCommandTokenizerTest {

    private final CliMapper cliMapper = Mappers.getMapper(CliMapper.class);

    @Test
    void givenQuotedAndEscapedCliCommands_whenParse_thenTokenizesAccurately() {
        ParsedCliCommand simple = CliCommandTokenizer.parse("  ping  ", false);
        Assertions.assertThat(simple.rawCommand()).isEqualTo("ping");
        Assertions.assertThat(simple.commandName()).isEqualTo("PING");
        Assertions.assertThat(simple.subCommand()).isNull();
        Assertions.assertThat(simple.arguments()).isEmpty();
        Assertions.assertThat(simple.acknowledgeWarning()).isFalse();

        ParsedCliCommand complex = CliCommandTokenizer.parse(
                "SET \"user:101 name\" 'John \\'Doe\\'' EX 60 \"\"", true);
        Assertions.assertThat(complex.commandName()).isEqualTo("SET");
        Assertions.assertThat(complex.subCommand()).isEqualTo("USER:101 NAME");
        Assertions.assertThat(complex.arguments())
                .containsExactly("user:101 name", "John 'Doe'", "EX", "60", StringUtils.EMPTY);
        Assertions.assertThat(complex.acknowledgeWarning()).isTrue();

        ParsedCliCommand nullArgsDirect = new ParsedCliCommand("GET k", "get", " ", null, false);
        Assertions.assertThat(nullArgsDirect.subCommand()).isNull();
        Assertions.assertThat(nullArgsDirect.arguments()).isEmpty();
    }

    @Test
    void givenBlankOversizedOrMalformedCliCommands_whenParse_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> CliCommandTokenizer.parse(StringUtils.EMPTY, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CLI command must not be blank");

        Assertions.assertThatThrownBy(() -> new ParsedCliCommand(StringUtils.EMPTY, "GET", null, List.of(), false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CLI command must not be blank");

        Assertions.assertThatThrownBy(() -> new ParsedCliCommand("GET", StringUtils.EMPTY, null, List.of(), false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CLI command must not be blank");

        String oversized = StringUtils.repeat('a', 4097);
        Assertions.assertThatThrownBy(() -> CliCommandTokenizer.parse(oversized, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CLI command length must not exceed 4096 characters");

        Assertions.assertThatThrownBy(() -> CliCommandTokenizer.parse("SET \"unterminated", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unterminated quoted string in CLI command");

        Assertions.assertThatThrownBy(() -> CliCommandTokenizer.parse("SET key value\\", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Trailing escape character in CLI command");
    }

    @Test
    void givenCliSafetyPropertiesAndMapperInputs_whenConstructAndMap_thenNormalizesAndMapsRecursively() {
        CliSafetyProperties defaultProps = createProperties(false, null);
        Assertions.assertThat(defaultProps.allowedCommands())
                .isEqualTo(CliSafetyProperties.DEFAULT_ALLOWED_COMMANDS);

        CliSafetyProperties emptySetProps = createProperties(true, Set.of());
        Assertions.assertThat(emptySetProps.allowedCommands())
                .isEqualTo(CliSafetyProperties.DEFAULT_ALLOWED_COMMANDS);

        CliSafetyProperties blankSetProps = createProperties(true, Set.of(StringUtils.EMPTY, "  "));
        Assertions.assertThat(blankSetProps.allowedCommands())
                .isEqualTo(CliSafetyProperties.DEFAULT_ALLOWED_COMMANDS);

        CliSafetyProperties customProps = createProperties(true, Set.of(" get ", "ping"));
        Assertions.assertThat(customProps.enabled()).isTrue();
        Assertions.assertThat(customProps.allowedCommands()).containsExactlyInAnyOrder("GET", "PING");
        Assertions.assertThat(customProps.maxConcurrent()).isEqualTo(CliSafetyProperties.DEFAULT_MAX_CONCURRENT);
        Assertions.assertThat(customProps.maxRequestsPerWindow())
                .isEqualTo(CliSafetyProperties.DEFAULT_MAX_REQUESTS_PER_WINDOW);
        Assertions.assertThat(customProps.rateWindow()).isEqualTo(CliSafetyProperties.DEFAULT_RATE_WINDOW);

        CliSafetyProperties invalidLimiterProps = createProperties(0, -5, Duration.ZERO);
        Assertions.assertThat(invalidLimiterProps.maxConcurrent())
                .isEqualTo(CliSafetyProperties.DEFAULT_MAX_CONCURRENT);
        Assertions.assertThat(invalidLimiterProps.maxRequestsPerWindow())
                .isEqualTo(CliSafetyProperties.DEFAULT_MAX_REQUESTS_PER_WINDOW);
        Assertions.assertThat(invalidLimiterProps.rateWindow())
                .isEqualTo(CliSafetyProperties.DEFAULT_RATE_WINDOW);

        CliSafetyProperties nullAndNegativeDurationProps = createProperties(4, 50, null);
        Assertions.assertThat(nullAndNegativeDurationProps.maxConcurrent()).isEqualTo(4);
        Assertions.assertThat(nullAndNegativeDurationProps.maxRequestsPerWindow()).isEqualTo(50);
        Assertions.assertThat(nullAndNegativeDurationProps.rateWindow())
                .isEqualTo(CliSafetyProperties.DEFAULT_RATE_WINDOW);

        CliSafetyProperties negativeDurationProps = createProperties(3, 20, Duration.ofSeconds(-1));
        Assertions.assertThat(negativeDurationProps.rateWindow())
                .isEqualTo(CliSafetyProperties.DEFAULT_RATE_WINDOW);

        CliSafetyProperties positiveDurationProps = createProperties(5, 40, Duration.ofSeconds(12));
        Assertions.assertThat(positiveDurationProps.rateWindow()).isEqualTo(Duration.ofSeconds(12));

        new ApplicationContextRunner()
                .withUserConfiguration(CliPropertiesTestConfig.class)
                .withPropertyValues(
                        "rediboard.cli.allowlist-enabled=true",
                        "rediboard.cli.max-concurrent=6",
                        "rediboard.cli.max-requests-per-window=60",
                        "rediboard.cli.rate-window=25s")
                .run(context -> {
                    Assertions.assertThat(context).hasSingleBean(CliSafetyProperties.class);
                    CliSafetyProperties bound = context.getBean(CliSafetyProperties.class);
                    Assertions.assertThat(bound.enabled()).isTrue();
                    Assertions.assertThat(bound.allowlistEnabled()).isTrue();
                    Assertions.assertThat(bound.maxConcurrent()).isEqualTo(6);
                    Assertions.assertThat(bound.maxRequestsPerWindow()).isEqualTo(60);
                    Assertions.assertThat(bound.rateWindow()).isEqualTo(Duration.ofSeconds(25));
                });

        new ApplicationContextRunner()
                .withUserConfiguration(CliPropertiesTestConfig.class)
                .withPropertyValues("rediboard.cli.enabled=false")
                .run(context -> {
                    Assertions.assertThat(context).hasSingleBean(CliSafetyProperties.class);
                    CliSafetyProperties bound = context.getBean(CliSafetyProperties.class);
                    Assertions.assertThat(bound.enabled()).isFalse();
                });

        Assertions.assertThat(CliResultValue.ofArray(null).elements()).isEqualTo(List.of());
        Assertions.assertThat(
                new CliCommandCatalog(null, false).readOnlyCommands())
                .isEmpty();
        Assertions.assertThat(CliResultValue.ofString("a").type()).isEqualTo(CliResultValue.TYPE_STRING);
        Assertions.assertThat(CliResultValue.ofInteger(1L).type()).isEqualTo(CliResultValue.TYPE_INTEGER);
        Assertions.assertThat(CliResultValue.ofDouble(1.0).type()).isEqualTo(CliResultValue.TYPE_DOUBLE);
        Assertions.assertThat(CliResultValue.ofArray(List.of()).type()).isEqualTo(CliResultValue.TYPE_ARRAY);
        Assertions.assertThat(CliResultValue.ofNil().type()).isEqualTo(CliResultValue.TYPE_NIL);
        Assertions.assertThat(CliResultValue.ofStatus("OK").type()).isEqualTo(CliResultValue.TYPE_STATUS);
        Assertions.assertThat(CliResultValue.ofError("ERR").type()).isEqualTo(CliResultValue.TYPE_ERROR);
        Assertions.assertThat(cliMapper.toResponse(null)).isNull();
        Assertions.assertThat(cliMapper.toResultResponse(null)).isNull();

        CliExecutionResult nestedResult = CliExecutionResult.builder()
                .command("HGETALL user:1")
                .executionTimeMs(2L)
                .metadataDegraded(true)
                .result(CliResultValue.ofArray(List.of(
                        CliResultValue.ofString("field"),
                        CliResultValue.ofInteger(42L),
                        CliResultValue.ofDouble(3.5),
                        CliResultValue.ofNil(),
                        CliResultValue.ofStatus("OK"),
                        CliResultValue.ofError("ERR"))))
                .build();

        CliCommandResponse mapped = cliMapper.toResponse(nestedResult);
        Assertions.assertThat(mapped.command()).isEqualTo("HGETALL user:1");
        Assertions.assertThat(mapped.executionTimeMs()).isEqualTo(2L);
        Assertions.assertThat(mapped.metadataDegraded()).isTrue();
        Assertions.assertThat(mapped.result().type()).isEqualTo(CliResultValue.TYPE_ARRAY);
        Assertions.assertThat(mapped.result().value())
                .isEqualTo(List.of(
                        new CliResultResponse(CliResultValue.TYPE_STRING, "field"),
                        new CliResultResponse(CliResultValue.TYPE_INTEGER, 42L),
                        new CliResultResponse(CliResultValue.TYPE_DOUBLE, 3.5),
                        new CliResultResponse(CliResultValue.TYPE_NIL, null),
                        new CliResultResponse(CliResultValue.TYPE_STATUS, "OK"),
                        new CliResultResponse(CliResultValue.TYPE_ERROR, "ERR")));

        DangerousCommandException exception = new DangerousCommandException("Blocked");
        Assertions.assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BLOCKED_COMMAND);
        Assertions.assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        Assertions.assertThat(exception.getCommandRisk()).isNull();

        DangerousCommandException warningException =
                new DangerousCommandException("Warning", CliCommandRisk.EXPENSIVE);
        Assertions.assertThat(warningException.getCommandRisk()).isEqualTo(CliCommandRisk.EXPENSIVE);
    }

    private static CliSafetyProperties createProperties(boolean allowlistEnabled, Set<String> allowedCommands) {
        return new CliSafetyProperties(
                CliSafetyProperties.DEFAULT_ENABLED,
                allowlistEnabled,
                allowedCommands,
                CliSafetyProperties.DEFAULT_MAX_CONCURRENT,
                CliSafetyProperties.DEFAULT_MAX_REQUESTS_PER_WINDOW,
                CliSafetyProperties.DEFAULT_RATE_WINDOW);
    }

    private static CliSafetyProperties createProperties(
            int maxConcurrent, int maxRequestsPerWindow, Duration rateWindow) {
        return new CliSafetyProperties(
                CliSafetyProperties.DEFAULT_ENABLED,
                false,
                Set.of(),
                maxConcurrent,
                maxRequestsPerWindow,
                rateWindow);
    }

    @Configuration
    @EnableConfigurationProperties(CliSafetyProperties.class)
    static class CliPropertiesTestConfig {}
}
