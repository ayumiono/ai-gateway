package com.mysteel.ai.gateway.provider.openai.model;

import lombok.Data;

@Data
public class StreamEvent {
    private String id;
    private String event;
    private String data;
    private String httpStatus;
}
