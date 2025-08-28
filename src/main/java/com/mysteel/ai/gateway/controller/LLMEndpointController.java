package com.mysteel.ai.gateway.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;

import com.mysteel.ai.gateway.extensions.fallback.ProviderFallbackAdvisor;
import com.mysteel.ai.gateway.extensions.fallback.SimpleProviderSelector;
import com.mysteel.ai.gateway.extensions.guard.ClientConcurrentCheck;
import com.mysteel.ai.gateway.extensions.guard.Gatekeeper;
import com.mysteel.ai.gateway.extensions.guard.RequestRateLimiter;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.ProtocolTransformAdvisor;
import com.mysteel.ai.gateway.provider.ProxyExchangeAdvisor;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;

@RestController
@Slf4j
public class LLMEndpointController {
    
    @Autowired
    private SimpleProviderSelector selector;
    
    @Autowired
    private RestClient restClient;
    
    @Autowired
    private WebClient webClient;
    
    @Autowired
    private RequestRateLimiter rateLimiter;
    
    @PostMapping("/bge-m3/embeddings")
    public Mono<Void> embeddingsForBgeM3(ServerWebExchange exchange) {
        ProxyExchangeContext exchangeContext = ProxyExchangeContext.from(exchange);
        //手动设置model=bge-m3，保证逻辑通畅
        exchangeContext.setContext(ProxyExchangeContext.CTX_MODEL, "bge-m3");
        Flux<DataBuffer> responseEntity =exchangeContext.addAdvisors(
                new Gatekeeper(),
                new ProtocolTransformAdvisor(),
                new ProviderFallbackAdvisor(selector),
                new ProxyExchangeAdvisor(webClient)
                ).execute();
        return exchange.getResponse().writeAndFlushWith(responseEntity.map(Flux::just));
    }
    
	@PostMapping("/v1/embeddings")
	public Mono<Void> embeddings(ServerWebExchange exchange) {
	    Flux<DataBuffer> responseEntity =ProxyExchangeContext.from(exchange).addAdvisors(
	            new Gatekeeper(),
	            new ProtocolTransformAdvisor(),
	            new ProviderFallbackAdvisor(selector),
	            new ProxyExchangeAdvisor(webClient)
	            ).execute();
	    return exchange.getResponse().writeAndFlushWith(responseEntity.map(Flux::just));
	}
	
	@PostMapping("/v1/chat/completions")
	public Mono<Void> chatCompletions(ServerWebExchange exchange) {
		Instant startTime = Instant.now();
		String authHeader = exchange.getRequest()
				.getHeaders()
				.getFirst(HttpHeaders.AUTHORIZATION);

		return Mono.defer(() -> {

					Flux<DataBuffer> streaming = ProxyExchangeContext.from(exchange).addAdvisors(
							new Gatekeeper(),
							new ProtocolTransformAdvisor(),
							new ProxyExchangeAdvisor(webClient),
							new ClientConcurrentCheck(rateLimiter),
							new ProviderFallbackAdvisor(selector)
					).execute();
					return exchange.getResponse().writeAndFlushWith(streaming.map(Flux::just));
				})
				.doOnSubscribe(subscription -> {
					// 请求开始时间记录
					log.info(authHeader + "：Request started at: " + startTime);
				})
				.doOnSuccess(aVoid -> {
					Instant endTime = Instant.now();
					Duration duration = Duration.between(startTime, endTime);
					log.info(authHeader + "：Request completed in: " + duration.toMillis() + "ms");
				})
				.doOnError(throwable -> {
					Instant endTime = Instant.now();
					Duration duration = Duration.between(startTime, endTime);
					log.info(authHeader + "：Request failed after: " + duration.toMillis() + "ms, Error: " + throwable.getMessage());
				});
	}

}
