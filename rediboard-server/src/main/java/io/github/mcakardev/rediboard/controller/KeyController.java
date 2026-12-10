package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationCommand;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.StringKeyWriteCommand;
import io.github.mcakardev.rediboard.model.dto.request.BulkKeyOperationRequest;
import io.github.mcakardev.rediboard.model.dto.request.CreateStringKeyRequest;
import io.github.mcakardev.rediboard.model.dto.request.UpdateStringKeyRequest;
import io.github.mcakardev.rediboard.model.dto.response.BulkKeyOperationResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.KeyScanResponse;
import io.github.mcakardev.rediboard.model.dto.response.StringKeyDetailResponse;
import io.github.mcakardev.rediboard.service.KeyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/instances/{instanceId}/databases/{db}")
@RequiredArgsConstructor
public class KeyController {

    private static final String DEFAULT_COUNT_PARAM = "100";
    private static final String DEFAULT_FORCE_PARAM = "false";
    private static final String DEFAULT_OFFSET_PARAM = "0";

    private final KeyService keyService;
    private final KeyMapper keyMapper;

    @GetMapping("/keys")
    public Mono<KeyScanResponse> listKeys(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam(defaultValue = KeyScanQuery.DEFAULT_PATTERN) String pattern,
            @RequestParam(required = false) String excludePattern,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = KeyScanQuery.INITIAL_CURSOR) String cursor,
            @RequestParam(defaultValue = DEFAULT_COUNT_PARAM) int count) {
        KeyScanQuery query = KeyScanQuery.of(pattern, excludePattern, type, cursor, count);
        return keyService.scanKeys(instanceId, db, query).map(keyMapper::toKeyScanResponse);
    }

    @GetMapping("/key")
    public Mono<KeyDetailResponse> getKey(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @RequestParam(defaultValue = DEFAULT_FORCE_PARAM) boolean force,
            @RequestParam(defaultValue = KeyDetailQuery.INITIAL_CURSOR) String cursor,
            @RequestParam(defaultValue = DEFAULT_COUNT_PARAM) int count,
            @RequestParam(defaultValue = KeyDetailQuery.DEFAULT_PATTERN) String pattern,
            @RequestParam(defaultValue = DEFAULT_OFFSET_PARAM) long offset,
            @RequestParam(required = false) Integer limit,
            @RequestParam(defaultValue = KeyDetailQuery.DEFAULT_STREAM_START) String start,
            @RequestParam(defaultValue = KeyDetailQuery.DEFAULT_STREAM_END) String end) {
        int effectiveLimit = limit != null ? limit : count;
        KeyDetailQuery query =
                KeyDetailQuery.of(name, force, cursor, count, pattern, offset, effectiveLimit, start, end);
        return keyService.getKeyDetail(instanceId, db, query).map(keyMapper::toKeyDetailResponse);
    }

    @PostMapping("/keys")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<StringKeyDetailResponse> createKey(
            @PathVariable String instanceId,
            @PathVariable int db,
            @Valid @RequestBody CreateStringKeyRequest request) {
        StringKeyWriteCommand command = StringKeyWriteCommand.forCreate(
                request.key(), request.type(), request.value(), request.ttl());
        return keyService.createStringKey(instanceId, db, command).map(keyMapper::toStringKeyDetailResponse);
    }

    @PutMapping("/key")
    public Mono<StringKeyDetailResponse> updateKey(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @Valid @RequestBody UpdateStringKeyRequest request) {
        StringKeyWriteCommand command = new StringKeyWriteCommand(name, request.value(), request.ttl());
        return keyService.updateStringKey(instanceId, db, command).map(keyMapper::toStringKeyDetailResponse);
    }

    @DeleteMapping("/key")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteKey(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name) {
        return keyService.deleteKey(instanceId, db, name);
    }

    @PostMapping("/keys/bulk")
    public Mono<BulkKeyOperationResponse> executeBulkOperation(
            @PathVariable String instanceId,
            @PathVariable int db,
            @Valid @RequestBody BulkKeyOperationRequest request) {
        BulkKeyOperationCommand command =
                BulkKeyOperationCommand.of(request.operation(), request.keys(), request.ttl());
        return keyService.executeBulkOperation(instanceId, db, command).map(keyMapper::toBulkKeyOperationResponse);
    }
}
