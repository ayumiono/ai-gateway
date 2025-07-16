package com.mysteel.ai.gateway.provider.bge_m3.model;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonInclude.Include;

@JsonInclude(Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record EmbeddingResp(
        @JsonProperty("code") Integer code,
        @JsonProperty("data") Data data) {
    
    public record Data(
            @JsonProperty("text") List<String> text,
            @JsonProperty("dense") List<float[]> dense) {}
}
