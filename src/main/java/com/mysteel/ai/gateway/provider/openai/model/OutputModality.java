package com.mysteel.ai.gateway.provider.openai.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum OutputModality {

    @JsonProperty("audio")
    AUDIO,
    @JsonProperty("text")
    TEXT
    
}
