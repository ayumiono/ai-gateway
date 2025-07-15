package com.mysteel.ai.gateway.provider.openai.model;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * List of multiple embedding responses.
 *
 * @param <T> Type of the entities in the data list.
 * @param object Must have value "list".
 * @param data List of entities.
 * @param model ID of the model to use.
 * @param usage Usage statistics for the completion request.
 */
@JsonInclude(Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record EmbeddingList<T>(// @formatter:off
        @JsonProperty("object") String object,
        @JsonProperty("data") List<T> data,
        @JsonProperty("model") String model,
        @JsonProperty("usage") Usage usage) { // @formatter:on
}
