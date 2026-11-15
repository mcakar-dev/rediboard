package io.github.mcakardev.rediboard.model.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.github.mcakardev.rediboard.model.enums.CliCommandRisk;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        String error,
        String message,
        Instant timestamp,
        String path,
        CliCommandRisk commandRisk) {}
