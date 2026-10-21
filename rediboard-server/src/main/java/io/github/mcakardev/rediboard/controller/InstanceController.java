package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.InstanceMapper;
import io.github.mcakardev.rediboard.model.dto.response.ConnectionTestResponse;
import io.github.mcakardev.rediboard.model.dto.response.InstanceSummaryResponse;
import io.github.mcakardev.rediboard.service.InstanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/instances")
@RequiredArgsConstructor
public class InstanceController {

    private final InstanceService instanceService;
    private final InstanceMapper instanceMapper;

    @GetMapping
    public Flux<InstanceSummaryResponse> listInstances() {
        return instanceService.listInstances().map(instanceMapper::toResponse);
    }

    @PostMapping("/{instanceId}/test")
    public Mono<ConnectionTestResponse> testConnection(@PathVariable String instanceId) {
        return instanceService.testConnection(instanceId).map(instanceMapper::toTestResponse);
    }
}
