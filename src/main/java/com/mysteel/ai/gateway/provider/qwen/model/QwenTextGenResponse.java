package com.mysteel.ai.gateway.provider.qwen.model;

import com.mysteel.ai.gateway.provider.openai.model.FunctionTool;

import lombok.Data;

/**
 * for /v1/chatcompletions
 * 
 * @author xuelong.chen
 */
@Data
public class QwenTextGenResponse {
    
    private String requestId;
    private QwenTextGenOutput output;
    private QwenUsage usage;

    @Data
    public static class QwenTextGenOutput {
        private String finishReason;
        private QwenTextGenChoice[] choices;
    }
    
    @Data
    public static class QwenTextGenChoice {
        private String finishReason;
        private QwenMessage message;
    }
    
    @Data
    public static class QwenMessage {
        private String name;
        private String role;
        private Object content;
        private String reasoningContent;
        private FunctionTool[] toolCalls;
    }
}
