package com.mysteel.ai.gateway.controller;

import com.mysteel.ai.gateway.extensions.fallback.ProviderFallbackAdvisor;
import com.mysteel.ai.gateway.extensions.fallback.SimpleProviderSelector;
import com.mysteel.ai.gateway.extensions.guard.ClientConcurrentCheck;
import com.mysteel.ai.gateway.extensions.guard.Gatekeeper;
import com.mysteel.ai.gateway.extensions.guard.RequestRateLimiter;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.ProtocolTransformAdvisor;
import com.mysteel.ai.gateway.provider.ProxyExchangeAdvisor;
import com.mysteel.ai.gateway.schedule.AiRouteModelRule;
import com.mysteel.ai.gateway.schedule.AiRouteInfo;
import com.mysteel.ai.gateway.schedule.RouteScheduleJob;
import com.mysteel.ai.gateway.utils.JacksonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Random;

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

	@PostMapping("/**")
	public Mono<Void> proxyRequest(ServerWebExchange exchange) {
		ServerHttpRequest request = exchange.getRequest();
		ServerHttpResponse response = exchange.getResponse();

		return DataBufferUtils.join(request.getBody())
				.flatMap(dataBuffer -> {
					// 将DataBuffer转换为字节数组
					byte[] bytes = new byte[dataBuffer.readableByteCount()];
					dataBuffer.read(bytes);
					DataBufferUtils.release(dataBuffer); // 重要：释放缓冲区


					Map<String, Object> bodyMap = JacksonUtils.jsonToMap(new String(bytes, StandardCharsets.UTF_8));

					String modelName = (String) bodyMap.getOrDefault("model", "");

					if (StringUtils.isBlank(modelName)) {
						return handleError(response, "请求body中model不能为空");
					}

					AiRouteInfo aiRouteInfo = RouteScheduleJob.routeDTOMap.get(modelName);

					if (aiRouteInfo == null) {
						String msg = "未配置模型：" + modelName + "的网关路由，请联系网关管理员";

						log.info(msg);
						return handleError(response, msg);
					}

					if (aiRouteInfo.getModelInfos() == null || aiRouteInfo.getModelInfos().isEmpty()) {
						String msg = "未配置模型：" + modelName + "的目的模型，请联系网关管理员";

						log.info(msg);
						return handleError(response, msg);
					}

					System.out.println(new Random().nextInt(aiRouteInfo.getModelInfos().size()));
					AiRouteModelRule aiModelInfo = aiRouteInfo.getModelInfos().get(new Random().nextInt(aiRouteInfo.getModelInfos().size()));

					if (StringUtils.isEmpty(aiModelInfo.getUrl())) {
						String msg = "未配置模型：" + modelName + "的访问url，请联系网关管理员";

						log.info(msg);
						return handleError(response, msg);
					}

					// 构建下游请求
					return webClient.post()
							.uri(aiModelInfo.getUrl())
							.headers(headers -> {
								headers.addAll(exchange.getRequest().getHeaders());
								headers.remove("Authorization");

								headers.remove("Host");

								if (aiModelInfo.getKeys() != null && !aiModelInfo.getKeys().isEmpty()) {
									headers.add("Authorization", "Bearer " + aiModelInfo.getKeys().get(new Random().nextInt(aiModelInfo.getKeys().size())));
								}

							})
							.bodyValue(bytes)
							.exchangeToFlux(clientResponse -> {
								response.setStatusCode(clientResponse.statusCode());

								response.getHeaders().addAll(clientResponse.headers().asHttpHeaders());
								return clientResponse.bodyToFlux(DataBuffer.class);
							})
							.map(Flux::just)
							.as(response::writeAndFlushWith)
							.onErrorResume(e -> handleError(response, e.getMessage()));
				});
	}
    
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

	private Mono<Void> handleError(ServerHttpResponse response, String msg) {
		response.setStatusCode(org.springframework.http.HttpStatus.BAD_GATEWAY);
		String errorMessage = "Gateway error: " + msg;
		byte[] errorBytes = errorMessage.getBytes(StandardCharsets.UTF_8);
		return response.writeWith(Mono.just(response.bufferFactory().wrap(errorBytes)));
	}

}
