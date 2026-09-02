package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.InstanceMapper;
import io.github.mcakardev.rediboard.model.dto.response.InstanceSummaryResponse;
import io.github.mcakardev.rediboard.service.InstanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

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
}
