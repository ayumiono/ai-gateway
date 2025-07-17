package com.mysteel.ai.gateway.extensions.fallback;

import org.springframework.core.io.buffer.DataBuffer;

import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.CallAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisor;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisorChain;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.ProtocolTransformAdvisor;
import com.mysteel.ai.gateway.provider.exceptions.LLMProviderUnavailableException;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 在 {@link ProtocolTransformAdvisor} 执行之前，需要<br>
 * 1. 先选定好模型提供商，如果需要apiToken的，也要选中一个apiToken <br>
 * 2. 如果因为apiToken失效导致的llm请求失败，需要进行apiToken的轮换，并在更换完apiToken后再尝试发起一次调用 <br>
 * <p>
 * priority: DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 5
 */
@Slf4j
public class ProviderFallbackAdvisor implements StreamAdvisor, CallAdvisor {
    
    public ProviderFallbackAdvisor(SimpleProviderSelector selector) {
        this.selector = selector;
    }
    
    private SimpleProviderSelector selector;

	@Override
	public String getName() {
	    return "fallback";
	}
	
	@Override
	public int getOrder() {
	    return DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 5;
	}

	@Override
	public Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain) {
	    
	    log.debug("[{}] {} adviseCall invoked", exchangeContext.getRequestTrackId(), getName());
	    
	    return selector.candidate(exchangeContext).flatMap(llmProvider -> {
	        return callAdvisorChain.nextCall(exchangeContext).onErrorResume(throwable -> {
	            if (throwable instanceof LLMProviderUnavailableException) {
	                log.warn("[{}] 需要重新选择provider，原因：" + throwable.getMessage(), exchangeContext.getRequestTrackId());
	                return true;
	            }
	            return false;
	        }, throwable -> {
	            //触发apiToken failover机制
	            if (throwable instanceof LLMProviderUnavailableException.APITokenUnavailable) {
	                selector.handleUnavailableApiToken(exchangeContext);
	            }
	            
	            exchangeContext.fallbackReason(throwable);
	            
	            //再次尝试 FIXME 小心 StackOverflow
	            callAdvisorChain.rechainAfter(this);
	            exchangeContext.resetHttpProxyRequest();
	            return callAdvisorChain.nextCall(exchangeContext);
	        });
	    });
	}

	@Override
	public Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext, StreamAdvisorChain streamAdvisorChain) {
	    
	    log.debug("[{}] {} adviseStream invoked", exchangeContext.getRequestTrackId(), getName());
	    
	    return selector.candidate(exchangeContext).flatMapMany(llmProvider -> {
	        return streamAdvisorChain.nextStream(exchangeContext).onErrorResume(throwable -> {
	            if (throwable instanceof LLMProviderUnavailableException) {
	                log.warn("[{}] 需要重新选择provider，原因：" + throwable.getMessage(), exchangeContext.getRequestTrackId());
	                return true;
	            }
	            return false;
	         }, throwable -> {
	            //触发apiToken failover机制
	            if (throwable instanceof LLMProviderUnavailableException.APITokenUnavailable) {
	                selector.handleUnavailableApiToken(exchangeContext);
	            }
	            
	            exchangeContext.fallbackReason(throwable);
	            
	            //再次尝试 FIXME 小心 StackOverflow
	            streamAdvisorChain.rechainAfter(this);
	            exchangeContext.resetHttpProxyRequest();
	            return streamAdvisorChain.nextStream(exchangeContext);
	        });
	    });
	}
}
