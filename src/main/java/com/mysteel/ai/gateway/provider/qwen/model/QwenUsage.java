package com.mysteel.ai.gateway.provider.qwen.model;

import lombok.Data;

@Data
public class QwenUsage {
    private int inputTokens;
    private int outputTokens;
    private int totalTokens;
}
