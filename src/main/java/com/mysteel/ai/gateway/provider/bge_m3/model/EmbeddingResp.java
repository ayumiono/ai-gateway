package com.mysteel.ai.gateway.provider.bge_m3.model;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonInclude.Include;

@JsonInclude(Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record EmbeddingResp(
        @JsonProperty("code") int code,
        @JsonProperty("data") Data data,
        @JsonProperty("message") String message,
        @JsonProperty("success") boolean success) {
    
    public record Data(
            @JsonProperty("text") List<String> text,
            @JsonProperty("dense") List<double[]> dense) {}
}
