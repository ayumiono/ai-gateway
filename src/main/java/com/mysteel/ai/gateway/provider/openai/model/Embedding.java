package com.mysteel.ai.gateway.provider.openai.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents an embedding vector returned by embedding endpoint.
 *
 * @param index The index of the embedding in the list of embeddings.
 * @param embedding The embedding vector, which is a list of floats. The length of
 * vector depends on the model.
 * @param object The object type, which is always 'embedding'.
 */
@JsonInclude(Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record Embedding(// @formatter:off
        @JsonProperty("index") Integer index,
        @JsonProperty("embedding") float[] embedding,
        @JsonProperty("object") String object) { // @formatter:on

    /**
     * Create an embedding with the given index, embedding and object type set to
     * 'embedding'.
     * @param index The index of the embedding in the list of embeddings.
     * @param embedding The embedding vector, which is a list of floats. The length of
     * vector depends on the model.
     */
    public Embedding(Integer index, float[] embedding) {
        this(index, embedding, "embedding");
    }

}
