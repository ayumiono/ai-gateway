package com.mysteel.ai.gateway.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClient.RequestBodySpec;
import org.springframework.web.reactive.function.client.WebClient.RequestHeadersSpec;
import org.springframework.web.server.ServerWebExchange;

import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.CallAdvisorChain;
import com.mysteel.ai.gateway.extensions.fallback.ProviderFallbackAdvisor;
import com.mysteel.ai.gateway.extensions.fallback.SimpleProviderSelector;
import com.mysteel.ai.gateway.extensions.guard.ClientConcurrentCheck;
import com.mysteel.ai.gateway.extensions.guard.Gatekeeper;
import com.mysteel.ai.gateway.extensions.guard.RedisRequestRateLimiter;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.ProtocolTransformAdvisor;
import com.mysteel.ai.gateway.provider.ProxyExchangeAdvisor;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
public class LLMEndpointController {
    
    @Autowired
    private SimpleProviderSelector selector;
    
    @Autowired
    private RestClient restClient;
    
    @Autowired
    private WebClient webClient;
    
    @Autowired
    private RedisRequestRateLimiter rateLimiter;
    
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
		Flux<DataBuffer> streaming = ProxyExchangeContext.from(exchange).addAdvisors(
		        new Gatekeeper(),
		        new ProtocolTransformAdvisor(),
		        new ProxyExchangeAdvisor(webClient),
		        new ClientConcurrentCheck(rateLimiter),
		        new ProviderFallbackAdvisor(selector)
		        ).execute();
		return exchange.getResponse().writeAndFlushWith(streaming.map(Flux::just));
	}
	
	@PostMapping("/demo/chat/completions2")
    public Mono<Void> test2(ServerWebExchange exchange) throws InterruptedException {
	    WebClient webClient = WebClient.builder().build();
	    
	    String body = "{"
	            + "    \"model\": \"deepseek-v3\","
	            + "    \"messages\": ["
	            + "        {"
	            + "            \"role\": \"user\","
	            + "            \"content\": \"who are you?\""
	            + "        }"
	            + "    ],"
	            + "    \"stream\": true"
	            + "}";
	    webClient.post().uri("https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions")
	        .bodyValue(body)
	        .header("Authorization", "Bearer sk-ccc5d2c1468f4d0a9d413414d1984d50")
	        .retrieve()
	        .bodyToFlux(DataBuffer.class)
	        .subscribe(dataBuffer -> {
	            byte[] chunk = new byte[dataBuffer.readableByteCount()];
	            dataBuffer.read(chunk);
	            System.out.println(new String(chunk));
	        });
	    Thread.sleep(100000);
	    return Mono.empty();
	}
	
	@PostMapping("/demo/chat/completions")
	public Mono<Void> test(ServerWebExchange exchange) {
	    
	    WebClient webClient = WebClient.builder().build();
		
		// original HTTP Request Body
		Flux<DataBuffer> originalHttpRequestBody = exchange.getRequest().getBody();

		RequestBodySpec requestBodySpec = webClient.post()
				.uri("https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions");

		// transform HTTP Request Body
		RequestHeadersSpec<?> requestHeadersSpec = requestBodySpec.body(originalHttpRequestBody, DataBuffer.class);

		// transform HTTP Request Headers
		exchange.getRequest().getHeaders().forEach((header, headerValue) -> {
			requestHeadersSpec.header(header, headerValue.get(0));
			requestHeadersSpec.header("Authorization", "Bearer sk-ccc5d2c1468f4d0a9d413414d1984d50");
		});

		// send AI Request
		Flux<DataBuffer> streaming = requestHeadersSpec.exchangeToFlux(resp -> {
			// transform HTTP Response HTTP Headers before AI-Proxy
			HttpHeaders originalHttpHeaders = resp.headers().asHttpHeaders();
			exchange.getResponse().getHeaders().addAll(originalHttpHeaders);
			
			Flux<DataBuffer> eventStream = resp.bodyToFlux(DataBuffer.class);
			return eventStream;
		}).doOnError(err -> {
			System.out.println("doOnError invoked:" + err.getMessage());
		}).doOnCancel(() -> {
			System.out.println("doOnCancel invoked");
		});

//		return exchange.getResponse().writeAndFlushWith(Mono.just(Mono.just(exchange.getResponse().bufferFactory().wrap("hello world".getBytes()))));
		
		// transform HTTP Response Body before AI-Proxy

		// AI-Proxy @see org.springframework.cloud.gateway.filter.NettyWriteResponseFilter
		return exchange.getResponse().writeAndFlushWith(streaming.map(dataBuffer -> {
		    byte[] chunk = new byte[dataBuffer.readableByteCount()];
		    dataBuffer.read(chunk);
		    System.out.println(new String(chunk));
		    dataBuffer.readPosition(0);
		    return Flux.just(dataBuffer);
		}).onErrorMap(throwable -> {
		    System.out.println(throwable);
		    return throwable;
		}));
//		return exchange.getResponse().setComplete();
	}

}
