package com.mysteel.ai.gateway.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.stereotype.Component;

import com.mysteel.ai.gateway.config.APIKeyProvider.APIKeyAuthenticationException;

import reactor.core.publisher.Mono;

@Component
public class APIKeyAuthenticationManager implements ReactiveAuthenticationManager {

    @Autowired
    private APIKeyRetrieveService retrieveService;
    
    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        return Mono.justOrEmpty(authentication)
                .filter((a) -> a instanceof BearerTokenAuthenticationToken)
                .cast(BearerTokenAuthenticationToken.class)
                .map(BearerTokenAuthenticationToken::getToken)
                .flatMap(this.retrieveService::retrieve)
                .cast(Authentication.class)
                .onErrorMap(Exception.class, this::onError);
    }

    private AuthenticationException onError(Exception ex) {
        if (ex instanceof APIKeyAuthenticationException) {
            return (APIKeyAuthenticationException) ex;
        }
        return new AuthenticationServiceException(ex.getMessage(), ex);
    }
}
