package io.github.mcakardev.rediboard.util;

import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.exception.DangerousCommandException;
import io.github.mcakardev.rediboard.mapper.CliMapper;
import io.github.mcakardev.rediboard.model.domain.CliExecutionResult;
import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import io.github.mcakardev.rediboard.model.dto.response.CliCommandResponse;
import io.github.mcakardev.rediboard.model.dto.response.CliResultResponse;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import java.util.List;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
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
        CliSafetyProperties defaultProps = new CliSafetyProperties(false, null);
        Assertions.assertThat(defaultProps.allowedCommands())
                .isEqualTo(CliSafetyProperties.DEFAULT_ALLOWED_COMMANDS);

        CliSafetyProperties emptySetProps = new CliSafetyProperties(true, Set.of());
        Assertions.assertThat(emptySetProps.allowedCommands())
                .isEqualTo(CliSafetyProperties.DEFAULT_ALLOWED_COMMANDS);

        CliSafetyProperties blankSetProps = new CliSafetyProperties(true, Set.of(StringUtils.EMPTY, "  "));
        Assertions.assertThat(blankSetProps.allowedCommands())
                .isEqualTo(CliSafetyProperties.DEFAULT_ALLOWED_COMMANDS);

        CliSafetyProperties customProps = new CliSafetyProperties(true, Set.of(" get ", "ping"));
        Assertions.assertThat(customProps.allowedCommands()).containsExactlyInAnyOrder("GET", "PING");

        Assertions.assertThat(CliResultValue.ofArray(null).value()).isEqualTo(List.of());
        Assertions.assertThat(cliMapper.toResponse(null)).isNull();
        Assertions.assertThat(cliMapper.toResultResponse(null)).isNull();

        CliExecutionResult nestedResult = CliExecutionResult.builder()
                .command("HGETALL user:1")
                .executionTimeMs(2L)
                .result(new CliResultValue(
                        CliResultValue.TYPE_ARRAY,
                        List.of(CliResultValue.ofString("field"), "raw-scalar")))
                .build();

        CliCommandResponse mapped = cliMapper.toResponse(nestedResult);
        Assertions.assertThat(mapped.command()).isEqualTo("HGETALL user:1");
        Assertions.assertThat(mapped.executionTimeMs()).isEqualTo(2L);
        Assertions.assertThat(mapped.result().type()).isEqualTo(CliResultValue.TYPE_ARRAY);
        Assertions.assertThat(mapped.result().value())
                .isEqualTo(List.of(new CliResultResponse(CliResultValue.TYPE_STRING, "field"), "raw-scalar"));

        DangerousCommandException exception = new DangerousCommandException("Blocked");
        Assertions.assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BLOCKED_COMMAND);
        Assertions.assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
