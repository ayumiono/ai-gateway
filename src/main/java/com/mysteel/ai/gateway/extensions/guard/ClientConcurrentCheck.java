package com.mysteel.ai.gateway.extensions.guard;

import org.springframework.core.io.buffer.DataBuffer;

import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.CallAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisor;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisorChain;
import com.mysteel.ai.gateway.model.APIKey;
import com.mysteel.ai.gateway.model.ErrorMessage.BussinessException;
import com.mysteel.armoury.component.commons.core.utils.ArmoStrUtil;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * global share singleton
 * <p>
 * priority: DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 2
 */
@RequiredArgsConstructor
@Slf4j
public class ClientConcurrentCheck implements StreamAdvisor, CallAdvisor {
    
    private final RequestRateLimiter requestRateLimiter;
    
    @Override
    public String getName() {
        return "client-concurrency-control";
    }

    @Override
    public int getOrder() {
        return DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 2;
    }

    @Override
    public Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain) {
        
        log.debug("[{}] {} adviseCall invoked", exchangeContext.getRequestTrackId(), getName());
        
        APIKey apiKey = exchangeContext.getAPIKey();
        String clientId = apiKey.getId();
        //TODO 临时
        if (ArmoStrUtil.isBlank(clientId)) {
            clientId = apiKey.getName();
        }
        return this.requestRateLimiter.isAllowed("llm_client", clientId, apiKey.getRestriction().getConcurrent())
        .publishOn(Schedulers.boundedElastic())
        .flatMap(rateLimiterResponse -> {
            if (rateLimiterResponse.isAllowed()) {
                return callAdvisorChain.nextCall(exchangeContext);
            } else {
                return Mono.error(BussinessException.TOO_MANY_REQUEST);
            }
        });
    }

    @Override
    public Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext, StreamAdvisorChain streamAdvisorChain) {
        
        log.debug("[{}] {} adviseStream invoked", exchangeContext.getRequestTrackId(), getName());
        
        APIKey apiKey = exchangeContext.getAPIKey();
        String clientId = apiKey.getId();
        //TODO 临时
        if (ArmoStrUtil.isBlank(clientId)) {
            clientId = apiKey.getName();
        }
        return this.requestRateLimiter.isAllowed("llm_client", clientId, apiKey.getRestriction().getConcurrent())
        .publishOn(Schedulers.boundedElastic())
        .flatMapMany(rateLimiterResponse -> {
            if (rateLimiterResponse.isAllowed()) {
                return streamAdvisorChain.nextStream(exchangeContext);
            } else {
                return Flux.error(BussinessException.TOO_MANY_REQUEST);
            }
        });
    }

}
