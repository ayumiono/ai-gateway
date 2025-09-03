package com.mysteel.ai.gateway.provider;

import java.net.URI;
import java.time.Duration;

import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.util.Assert;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.CallAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisor;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisorChain;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.Config.ProviderConfig.Failover;
import com.mysteel.ai.gateway.provider.Config.RetryOnFailure;
import com.mysteel.ai.gateway.provider.exceptions.CanRetryException;
import com.mysteel.ai.gateway.provider.exceptions.LLMProviderUnavailableException;
import com.mysteel.ai.gateway.utils.StringUtils;
import com.mysteel.armoury.component.commons.core.utils.ArmoStrUtil;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.util.retry.Retry;

/**
 * advisor链最后一步，LLM请求转发
 * <p>
 * priority: Ordered.LOWEST_PRECEDENCE
 */
@Slf4j
public class ProxyExchangeAdvisor implements StreamAdvisor, CallAdvisor {
    
    public ProxyExchangeAdvisor(WebClient webClient) {
        this.webClient = webClient;
    }
    
    private final WebClient webClient;

	@Override
	public String getName() {
		return "exchange";
	}

	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE;
	}
	
	@Override
    public Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain) {
	    
	    log.debug("[{}] {} adviseCall invoked", exchangeContext.getRequestTrackId(), getName());
        
	    Assert.notNull(exchangeContext, "the exchangeContext cannot be null");
        Assert.notNull(callAdvisorChain, "the callAdvisorChain cannot be null");
        
        RetryOnFailure retryOnFailure = exchangeContext.getActiveProvider().getProviderConfig().getRetryOnFailure();
        
        Failover failover =  exchangeContext.getActiveProvider().getProviderConfig().getFailover();

        log.debug("[{}] request body:{}", exchangeContext.getRequestTrackId(), new String(exchangeContext.getRequestBody()));
        
        return this.webClient.post().uri(u -> {
                    String domain = exchangeContext.getString(ProxyExchangeContext.CTX_LLM_PROVIDER_DOMAIN);
                    u.scheme(exchangeContext.getActiveProvider().getProviderConfig().getSchema());
                    if (ArmoStrUtil.contains(domain, ":")) {
                        String[] ipAndPort = domain.split(":");
                        u.host(ipAndPort[0]);
                        u.port(Integer.parseInt(ipAndPort[1]));
                    } else {
                        u.host(domain);
                    }
                    u.path(exchangeContext.getString(ProxyExchangeContext.CTX_API_NAME));
                    URI uri = u.build();
                    return uri;
                })
                .headers(headers -> headers.addAll(exchangeContext.getHttpRequestHeaders()))
                .body(Mono.just(exchangeContext.getRequestBody()), byte[].class)
                .exchangeToMono(resp -> {
                    HttpHeaders originalHttpHeaders = resp.headers().asHttpHeaders();
                    exchangeContext.setOriginalResponseHeaders(originalHttpHeaders);
                    if (resp.statusCode().is2xxSuccessful()) {
                        //是否有其他情况？TODO
                        return resp.bodyToMono(DataBuffer.class);
                    } else if (failover.isEnabled() && StringUtils.matchStatus(resp.statusCode().value(), failover.getFailoverOnStatus())) {
                        return Mono.error(new LLMProviderUnavailableException.APITokenUnavailable(resp.statusCode().value()));
                    } else if (StringUtils.matchStatus(resp.statusCode().value(), retryOnFailure.getRetryOnStatus())) {
                        return Mono.error(new CanRetryException());
                    } else {
                        log.warn("[{}] 错误响应码:{}", exchangeContext.getRequestTrackId(), resp.statusCode().value());

                        return Mono.error(new LLMProviderUnavailableException("错误响应码，即将尝试切换provider后重试"));
                    }
                })
                //retry根据最初的错误类型进行重试，所以必须在errorMap之前
                .retryWhen(Retry.backoff(retryOnFailure.isEnabled() ? retryOnFailure.getMaxRetries() - 1 : 0, Duration.ofSeconds(1)) //FIXME
                        .maxBackoff(Duration.ofSeconds(5)) //FIXME
                        .filter(throwable -> {
                            /*
                             * WebClientResponseException is thrown when a response is received from the server, 
                             * but the HTTP status code indicates a client error (4xx) or server error (5xx)
                             * */
                            if (throwable instanceof WebClientResponseException.ServiceUnavailable || 
                                    throwable instanceof WebClientResponseException.GatewayTimeout ||
                                    throwable instanceof WebClientResponseException.InternalServerError ||
                                    throwable instanceof CanRetryException) {
                                return true;
                            }
                            
                            //WebClientRequestException: Connection timed out  是否需要重试？FIXME
                            
                            return false;
                        })
                        .doBeforeRetry(retrySignal -> {
                            log.debug("[{}] Retrying... attempt: " + retrySignal.totalRetriesInARow(), exchangeContext.getRequestTrackId());
                        })
                 )
                //将捕获的错误映射为上游advisor能识别的错误类型
                .onErrorMap(throwable -> {
                    /*
                     * WebClientRequestException signifies an issue that occurred before a response could even be attempted or received
                     * 
                     * Network issues
                     * Request encoding/serialization errors
                     * Client-side timeouts：WebClientRequestException: Connection timed out
                     * Invalid URI or header configurations：WebClientRequestException: Invalid scheme [xxx]
                    */
                    if (throwable instanceof WebClientRequestException) {
                        return new LLMProviderUnavailableException("请求失败，即将尝试切换provider后重试", throwable);
                    }
                    
                    if (throwable instanceof WebClientResponseException) {
                        return new LLMProviderUnavailableException("请求失败，即将尝试切换provider后重试", throwable);
                    }
                    
                    if (throwable instanceof CanRetryException) {
                        //如果匹配retry status code但超过了重试次数限制，CanRetryException也会在这里被捕获
                        return new LLMProviderUnavailableException(String.format("重试失败%d次后依旧失败，即将尝试切换provider后重试", retryOnFailure.getMaxRetries() - 1), throwable);
                    }
                    
                    if (throwable instanceof LLMProviderUnavailableException) {
                        return throwable;
                    }
                    
                    return new LLMProviderUnavailableException("请求失败，即将尝试切换provider后重试", throwable);
                })
                .doOnCancel(() -> {
                    //当客户端中断请求（如超过read timeout）时，会触发onCancel
                    log.info("{} Request canceled", exchangeContext.toString());
                })
                // 将advisor chain执行Scheduler从WebClient reactor scheduler切换成boundedElastic，以支持某些advisor中的block操作
                .publishOn(Schedulers.boundedElastic());
    }

	@Override
    public Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext, StreamAdvisorChain streamAdvisorChain) {
	    
	    log.debug("[{}] {} adviseStream invoked", exchangeContext.getRequestTrackId(), getName());
	    
	    Assert.notNull(exchangeContext, "the exchangeContext cannot be null");
	    Assert.notNull(streamAdvisorChain, "the streamAdvisorChain cannot be null");
	    
	    RetryOnFailure retryOnFailure = exchangeContext.getActiveProvider().getProviderConfig().getRetryOnFailure();
	    
	    Failover failover =  exchangeContext.getActiveProvider().getProviderConfig().getFailover();

	    log.debug("[{}] request body:{}", exchangeContext.getRequestTrackId(), new String(exchangeContext.getRequestBody()));
	    
        return this.webClient.post().uri(u -> {
                    String domain = exchangeContext.getString(ProxyExchangeContext.CTX_LLM_PROVIDER_DOMAIN);
                    u.scheme(exchangeContext.getActiveProvider().getProviderConfig().getSchema());
                    if (ArmoStrUtil.contains(domain, ":")) {
                        String[] ipAndPort = domain.split(":");
                        u.host(ipAndPort[0]);
                        u.port(Integer.parseInt(ipAndPort[1]));
                    } else {
                        u.host(domain);
                    }
                    u.path(exchangeContext.getString(ProxyExchangeContext.CTX_API_NAME));
                    URI uri = u.build();
                    return uri;
                })
                .headers(headers -> headers.addAll(exchangeContext.getHttpRequestHeaders()))
                .body(Mono.just(exchangeContext.getRequestBody()), byte[].class)
                .exchangeToFlux(resp -> {
                    HttpHeaders originalHttpHeaders = resp.headers().asHttpHeaders();
                    exchangeContext.setOriginalResponseHeaders(originalHttpHeaders);
                    if (resp.statusCode().is2xxSuccessful()) {
                        //是否有其他情况？TODO
                        return resp.bodyToFlux(DataBuffer.class);
                    } else if (failover.isEnabled() && StringUtils.matchStatus(resp.statusCode().value(), failover.getFailoverOnStatus())) {
                        return Flux.error(new LLMProviderUnavailableException.APITokenUnavailable(resp.statusCode().value()));
                    } else if (StringUtils.matchStatus(resp.statusCode().value(), retryOnFailure.getRetryOnStatus())) {
                        return Flux.error(new CanRetryException());
                    } else {
                        log.warn("[{}] 错误响应码:{}", exchangeContext.getRequestTrackId(), resp.statusCode().value());
                        return Flux.error(new LLMProviderUnavailableException("错误响应码，即将尝试切换provider后重试"));
                    }
                })
                //retry根据最初的错误类型进行重试，所以必须在errorMap之前
                .retryWhen(Retry.backoff(retryOnFailure.isEnabled() ? retryOnFailure.getMaxRetries() - 1 : 0, Duration.ofSeconds(1)) //FIXME
                        .maxBackoff(Duration.ofSeconds(5)) //FIXME
                        .filter(throwable -> {
                            /*
                             * WebClientResponseException is thrown when a response is received from the server, 
                             * but the HTTP status code indicates a client error (4xx) or server error (5xx)
                             * */
                            if (throwable instanceof WebClientResponseException.ServiceUnavailable || 
                                    throwable instanceof WebClientResponseException.GatewayTimeout ||
                                    throwable instanceof WebClientResponseException.InternalServerError ||
                                    throwable instanceof CanRetryException) {
                                return true;
                            }
                            
                            //WebClientRequestException: Connection timed out  是否需要重试？FIXME
                            
                            return false;
                        })
                        .doBeforeRetry(retrySignal -> {
                            log.debug("[{}] Retrying... attempt: " + retrySignal.totalRetriesInARow(), exchangeContext.getRequestTrackId());
                        })
                 )
                //将捕获的错误映射为上游advisor能识别的错误类型
                .onErrorMap(throwable -> {
                    /*
                     * WebClientRequestException signifies an issue that occurred before a response could even be attempted or received
                     * 
                     * Network issues
                     * Request encoding/serialization errors
                     * Client-side timeouts：WebClientRequestException: Connection timed out
                     * Invalid URI or header configurations：WebClientRequestException: Invalid scheme [xxx]
                    */
                    log.error("[{}] 调用下游报错:", exchangeContext.getRequestTrackId(), throwable);

                    if (throwable instanceof WebClientRequestException) {
                        return new LLMProviderUnavailableException("请求失败，即将尝试切换provider后重试", throwable);
                    }
                    
                    if (throwable instanceof WebClientResponseException) {
                        return new LLMProviderUnavailableException("请求失败，即将尝试切换provider后重试", throwable);
                    }
                    
                    if (throwable instanceof CanRetryException) {
                        //如果匹配retry status code但超过了重试次数限制，CanRetryException也会在这里被捕获
                        return new LLMProviderUnavailableException(String.format("重试失败%d次后依旧失败，即将尝试切换provider后重试", retryOnFailure.getMaxRetries() - 1), throwable);
                    }
                    
                    if (throwable instanceof LLMProviderUnavailableException) {
                        return throwable;
                    }
                    
                    return new LLMProviderUnavailableException("请求失败，即将尝试切换provider后重试", throwable);
                })
                .doOnCancel(() -> {
                    //当客户端中断请求（如超过read timeout）时，会触发onCancel
                    log.info("{} Request canceled", exchangeContext.toString());
                })
                // 将advisor chain执行Scheduler从WebClient reactor scheduler切换成boundedElastic，以支持某些advisor中的block操作
                .publishOn(Schedulers.boundedElastic());
    }
}
