package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.MonitoringMapper;
import io.github.mcakardev.rediboard.model.dto.response.RedisInfoResponse;
import io.github.mcakardev.rediboard.service.MonitoringService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/instances/{instanceId}")
@RequiredArgsConstructor
public class MonitoringController {

    private static final String DEFAULT_SECTION = "all";

    private final MonitoringService monitoringService;
    private final MonitoringMapper monitoringMapper;

    @GetMapping("/info")
    public Mono<RedisInfoResponse> getInstanceInfo(
            @PathVariable String instanceId,
            @RequestParam(defaultValue = DEFAULT_SECTION) String section) {
        return monitoringService.getInstanceInfo(instanceId, section).map(monitoringMapper::toInfoResponse);
    }
}
