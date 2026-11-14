package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.CliExecutionResult;
import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.dto.response.CliCommandResponse;
import io.github.mcakardev.rediboard.model.dto.response.CliResultResponse;
import java.util.List;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CliMapper {

    CliCommandResponse toResponse(CliExecutionResult executionResult);

    default CliResultResponse toResultResponse(CliResultValue resultValue) {
        if (resultValue == null) {
            return null;
        }
        Object mappedValue = resultValue.value();
        if (mappedValue instanceof List<?> listValue) {
            mappedValue = listValue.stream()
                    .map(element -> element instanceof CliResultValue child
                            ? toResultResponse(child)
                            : element)
                    .toList();
        }
        return new CliResultResponse(resultValue.type(), mappedValue);
    }
}
