package io.github.mcakardev.rediboard.model.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public sealed interface KeyDetailResponse
        permits StringKeyDetailResponse,
                HashKeyDetailResponse,
                SetKeyDetailResponse,
                ListKeyDetailResponse,
                ZSetKeyDetailResponse,
                StreamKeyDetailResponse {

    @JsonProperty("key")
    String key();

    @JsonProperty("type")
    String type();

    @JsonProperty("ttl")
    long ttl();

    @JsonProperty("memoryUsageBytes")
    long memoryUsageBytes();
}
