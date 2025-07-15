package com.mysteel.ai.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.security.web.server.authentication.AuthenticationWebFilter;
import org.springframework.security.web.server.authentication.ServerAuthenticationFailureHandler;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;

import com.mysteel.ai.gateway.extensions.guard.InMemoryRequestRateLimiter;
import com.mysteel.ai.gateway.extensions.guard.RedisRequestRateLimiter;
import com.mysteel.ai.gateway.model.ErrorMessage;
import com.mysteel.ai.gateway.utils.JacksonUtils;

import reactor.core.publisher.Mono;

@ComponentScan(basePackages = "com.mysteel.ai.gateway")
@Configuration
@EnableWebFluxSecurity
public class AppAutoConfiguration {
    
    @Order(Ordered.HIGHEST_PRECEDENCE)
    @Bean
    SecurityWebFilterChain simple(ServerHttpSecurity http, APIKeyProvider tokenProvider,
            ReactiveAuthenticationManager reactiveAuthenticationManager) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .addFilterAt(apiKeyAuthenticationFilter(tokenProvider, reactiveAuthenticationManager), SecurityWebFiltersOrder.AUTHENTICATION)
                .build();
    }
    
    private AuthenticationWebFilter apiKeyAuthenticationFilter(APIKeyProvider tokenProvider, ReactiveAuthenticationManager reactiveAuthenticationManager) {
        AuthenticationWebFilter filter = new AuthenticationWebFilter(reactiveAuthenticationManager);
        filter.setServerAuthenticationConverter(tokenProvider);
        filter.setAuthenticationFailureHandler(new AuthenticationFailureHandler());
        return filter;
    }
    
    private static class AuthenticationFailureHandler implements ServerAuthenticationFailureHandler {
        @Override
        public Mono<Void> onAuthenticationFailure(WebFilterExchange webFilterExchange,
                AuthenticationException exception) {
            webFilterExchange.getExchange().getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            DataBuffer resp = webFilterExchange.getExchange().getResponse().bufferFactory().wrap(JacksonUtils.mustWriteValueAsBytes(ErrorMessage.INCORRECT_API_KEY));
            return webFilterExchange.getExchange().getResponse().writeAndFlushWith(Mono.just(Mono.just(resp)));
        }
    }

    @Order(Ordered.HIGHEST_PRECEDENCE)
    @Deprecated
    SecurityWebFilterChain apiHttpSecurity(ServerHttpSecurity http, APIKeyProvider tokenProvider,
            ReactiveAuthenticationManager reactiveAuthenticationManager) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .authenticationManager(reactiveAuthenticationManager)
                .exceptionHandling(exceptionHandling -> {
                    exceptionHandling.accessDeniedHandler((swe, e) -> {
                        swe.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                        return swe.getResponse()
                                .writeWith(Mono.just(new DefaultDataBufferFactory().wrap("FORBIDDEN".getBytes())));
                    });
                    exceptionHandling.authenticationEntryPoint((swe, e) -> {
                        swe.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                        return swe.getResponse()
                                .writeWith(Mono.just(new DefaultDataBufferFactory().wrap("UNAUTHORIZED".getBytes())));
                    });
                })
                .oauth2ResourceServer(oauth2ResourceServerSpec -> {
                    oauth2ResourceServerSpec.jwt(jwtSpec -> {
                        jwtSpec.jwtDecoder(null);
                        jwtSpec.jwtAuthenticationConverter(null);
                        jwtSpec.publicKey(null);
                    });
                })
                .authorizeExchange(authorizeExchangeSpec -> {
                    authorizeExchangeSpec.pathMatchers("").authenticated();
                })
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .addFilterAt(new APIKeyAuthenticationFilter(tokenProvider), SecurityWebFiltersOrder.HTTP_BASIC)
                .build();
    }
    
    @Bean
    public RedisRequestRateLimiter rateRequestLimiter() {
        InMemoryRequestRateLimiter fallback = new InMemoryRequestRateLimiter();
        RedisRequestRateLimiter limiter = new RedisRequestRateLimiter();
        limiter.setFallback(fallback);
        return limiter;
    }
}
