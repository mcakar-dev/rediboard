package io.github.mcakardev.rediboard.model.dto.request;

import jakarta.validation.constraints.NotBlank;

public record CliCommandRequest(
        @NotBlank(message = "CLI command must not be blank") String command,
        Boolean acknowledgeWarning) {
}
