package com.mysteel.ai.gateway.provider.qwen.model;

import lombok.Data;

@Data
public class QwenTextEmbeddingResponse {
    private String requestId;
    private QwenTextEmbeddingOutput qwenTextEmbeddingOutput;
    private QwenUsage usage;
    
    @Data
    public static class QwenTextEmbeddingOutput {
        private String requestId;
        private QwenTextEmbeddings[] embeddings;
    }
    
    @Data
    public static class QwenTextEmbeddings {
        private int textIndex;
        private double[] embedding;
    }
}
