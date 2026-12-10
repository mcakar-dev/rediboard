package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.CliMapper;
import io.github.mcakardev.rediboard.model.dto.request.CliCommandRequest;
import io.github.mcakardev.rediboard.model.dto.response.CliCommandResponse;
import io.github.mcakardev.rediboard.service.CliService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/instances/{instanceId}/databases/{db}/cli")
@RequiredArgsConstructor
@Tag(name = "CLI", description = "Interactive Redis CLI command execution with safety guardrails")
public class CliController {

    private static final String REQUEST_NULL_MESSAGE = "CLI command request must not be null";

    private final CliService cliService;
    private final CliMapper cliMapper;

    @PostMapping
    @Operation(summary = "Execute a Redis CLI command against the selected instance and database")
    public Mono<CliCommandResponse> executeCommand(
            @PathVariable String instanceId,
            @PathVariable int db,
            @Valid @RequestBody(required = false) CliCommandRequest request) {
        if (request == null) {
            return Mono.error(new IllegalArgumentException(REQUEST_NULL_MESSAGE));
        }
        boolean acknowledgeWarning = Boolean.TRUE.equals(request.acknowledgeWarning());
        return cliService
                .executeCommand(instanceId, db, request.command(), acknowledgeWarning)
                .map(cliMapper::toResponse);
    }
}
