package com.mysteel.ai.gateway.config;

import com.mysteel.ai.gateway.model.APIKey;

import reactor.core.publisher.Mono;

public interface APIKeyRetrieveService {

    public Mono<APIKey> retrieve(String token);
    
}
