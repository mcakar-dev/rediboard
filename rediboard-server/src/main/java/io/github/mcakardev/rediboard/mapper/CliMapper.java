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
        if (resultValue instanceof CliResultValue.CliArray array) {
            List<CliResultResponse> mappedElements = array.elements().stream()
                    .map(this::toResultResponse)
                    .toList();
            return new CliResultResponse(CliResultValue.TYPE_ARRAY, mappedElements);
        }
        if (resultValue instanceof CliResultValue.CliNil) {
            return new CliResultResponse(CliResultValue.TYPE_NIL, null);
        }
        if (resultValue instanceof CliResultValue.CliString str) {
            return new CliResultResponse(CliResultValue.TYPE_STRING, str.value());
        }
        if (resultValue instanceof CliResultValue.CliInteger integer) {
            return new CliResultResponse(CliResultValue.TYPE_INTEGER, integer.value());
        }
        if (resultValue instanceof CliResultValue.CliDouble dbl) {
            return new CliResultResponse(CliResultValue.TYPE_DOUBLE, dbl.value());
        }
        if (resultValue instanceof CliResultValue.CliStatus status) {
            return new CliResultResponse(CliResultValue.TYPE_STATUS, status.value());
        }
        CliResultValue.CliError error = (CliResultValue.CliError) resultValue;
        return new CliResultResponse(CliResultValue.TYPE_ERROR, error.value());
    }
}
