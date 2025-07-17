package com.mysteel.ai.gateway.provider.openai.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Creates an embedding vector representing the input text.
 *
 * @param <T> Type of the input.
 * @param input Input text to embed, encoded as a string or array of tokens. To embed
 * multiple inputs in a single request, pass an array of strings or array of token
 * arrays. The input must not exceed the max input tokens for the model (8192 tokens
 * for text-embedding-ada-002), cannot be an empty string, and any array must be 2048
 * dimensions or less.
 * @param model ID of the model to use.
 * @param encodingFormat The format to return the embeddings in. Can be either float
 * or base64.
 * @param dimensions The number of dimensions the resulting output embeddings should
 * have. Only supported in text-embedding-3 and later models.
 * @param user A unique identifier representing your end-user, which can help OpenAI
 * to monitor and detect abuse.
 */
@JsonInclude(Include.NON_NULL)
public record EmbeddingRequest<T>(// @formatter:off
        @JsonProperty("input") T input,
        @JsonProperty("model") String model,
        @JsonProperty("encoding_format") String encodingFormat,
        @JsonProperty("dimensions") Integer dimensions,
        @JsonProperty("user") String user) { // @formatter:on

    /**
     * Create an embedding request with the given input, model and encoding format set
     * to float.
     * @param input Input text to embed.
     * @param model ID of the model to use.
     */
    public EmbeddingRequest(T input, String model) {
        this(input, model, "float", null, null);
    }

    /**
     * Create an embedding request with the given input. Encoding format is set to
     * float and user is null and the model is set to 'text-embedding-ada-002'.
     * @param input Input text to embed.
     */
    public EmbeddingRequest(T input) {
        this(input, EmbeddingModel.TEXT_EMBEDDING_ADA_002.getValue());
    }

}
