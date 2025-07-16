package com.mysteel.ai.gateway.provider.bge_m3.model;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record EmbeddingReq(
        @JsonProperty("text") List<String> text,
        @JsonProperty("dense") boolean dense,
        @JsonProperty("sparse") boolean sparse,
        @JsonProperty("colbert_vecs") boolean colbert_vecs) {
    
}
