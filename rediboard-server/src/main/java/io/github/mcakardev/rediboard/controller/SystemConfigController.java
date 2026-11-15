package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.SystemConfigMapper;
import io.github.mcakardev.rediboard.model.dto.response.SystemConfigResponse;
import io.github.mcakardev.rediboard.service.SystemConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/config")
@RequiredArgsConstructor
@Tag(name = "System Config", description = "Runtime application feature flags and configuration")
public class SystemConfigController {

    private final SystemConfigService systemConfigService;
    private final SystemConfigMapper systemConfigMapper;

    @GetMapping
    @Operation(summary = "Get runtime application configuration")
    public Mono<SystemConfigResponse> getConfig() {
        return systemConfigService.getConfig().map(systemConfigMapper::toResponse);
    }
}
