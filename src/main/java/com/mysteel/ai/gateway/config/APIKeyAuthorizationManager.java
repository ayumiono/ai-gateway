package com.mysteel.ai.gateway.config;

import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.ReactiveAuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

@Deprecated
public class APIKeyAuthorizationManager implements ReactiveAuthorizationManager<ServerWebExchange> {

    @Override
    public Mono<AuthorizationDecision> check(Mono<Authentication> authentication, ServerWebExchange object) {
        // TODO Auto-generated method stub
        return null;
    }

}
