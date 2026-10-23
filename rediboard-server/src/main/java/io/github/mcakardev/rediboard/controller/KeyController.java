package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.dto.response.KeyScanResponse;
import io.github.mcakardev.rediboard.service.KeyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/instances/{instanceId}/databases/{db}/keys")
@RequiredArgsConstructor
public class KeyController {

    private static final String DEFAULT_COUNT_PARAM = "100";

    private final KeyService keyService;
    private final KeyMapper keyMapper;

    @GetMapping
    public Mono<KeyScanResponse> listKeys(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam(defaultValue = KeyScanQuery.DEFAULT_PATTERN) String pattern,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = KeyScanQuery.INITIAL_CURSOR) String cursor,
            @RequestParam(defaultValue = DEFAULT_COUNT_PARAM) int count) {
        KeyScanQuery query = KeyScanQuery.of(pattern, type, cursor, count);
        return keyService.scanKeys(instanceId, db, query).map(keyMapper::toKeyScanResponse);
    }
}
