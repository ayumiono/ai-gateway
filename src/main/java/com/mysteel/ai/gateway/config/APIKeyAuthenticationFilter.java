package com.mysteel.ai.gateway.config;

import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

import reactor.core.publisher.Mono;

@Deprecated
public class APIKeyAuthenticationFilter implements WebFilter {
    
    public APIKeyAuthenticationFilter(APIKeyProvider tokenProvider) {
        
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // TODO Auto-generated method stub
        return null;
    }

}
