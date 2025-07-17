package com.mysteel.ai.gateway.provider.openai.model;

/**
 * OpenAI Embeddings Models:
 * <a href="https://platform.openai.com/docs/models/embeddings">Embeddings</a>.
 */
public enum EmbeddingModel {

    /**
     * Most capable embedding model for both english and non-english tasks. DIMENSION:
     * 3072
     */
    TEXT_EMBEDDING_3_LARGE("text-embedding-3-large"),

    /**
     * Increased performance over 2nd generation ada embedding model. DIMENSION: 1536
     */
    TEXT_EMBEDDING_3_SMALL("text-embedding-3-small"),

    /**
     * Most capable 2nd generation embedding model, replacing 16 first generation
     * models. DIMENSION: 1536
     */
    TEXT_EMBEDDING_ADA_002("text-embedding-ada-002");

    public final String value;

    EmbeddingModel(String value) {
        this.value = value;
    }

    public String getValue() {
        return this.value;
    }

}
