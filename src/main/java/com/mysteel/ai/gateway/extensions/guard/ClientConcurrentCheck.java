package com.mysteel.ai.gateway.extensions.guard;

import org.springframework.core.io.buffer.DataBuffer;

import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.CallAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisor;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisorChain;
import com.mysteel.ai.gateway.model.APIKey;
import com.mysteel.ai.gateway.model.ErrorMessage.BussinessException;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * global share singleton
 * <p>
 * priority: DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 2
 */
@RequiredArgsConstructor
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
        APIKey apiKey = exchangeContext.getAPIKey();
        String clientId = apiKey.getId();
        return this.requestRateLimiter.isAllowed("llm_client", clientId, 10/*FIXME*/, apiKey.getRestriction().getConcurrent())
        .flatMap(rateLimiterResponse -> {
            if (rateLimiterResponse.isAllowed()) {
                return callAdvisorChain.nextCall(exchangeContext);
            } else {
                return Mono.error(BussinessException.CONCURRENT_LIMIT);
            }
        });
    }

    @Override
    public Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext, StreamAdvisorChain streamAdvisorChain) {
        APIKey apiKey = exchangeContext.getAPIKey();
        String clientId = apiKey.getId();
        return this.requestRateLimiter.isAllowed("llm_client", clientId, 10/*FIXME*/, apiKey.getRestriction().getConcurrent())
        .flatMapMany(rateLimiterResponse -> {
            if (rateLimiterResponse.isAllowed()) {
                return streamAdvisorChain.nextStream(exchangeContext);
            } else {
                return Flux.error(BussinessException.CONCURRENT_LIMIT);
            }
        });
    }

}
