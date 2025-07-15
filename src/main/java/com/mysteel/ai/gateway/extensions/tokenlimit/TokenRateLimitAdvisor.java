package com.mysteel.ai.gateway.extensions.tokenlimit;

import org.springframework.core.io.buffer.DataBuffer;

import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.CallAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisor;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisorChain;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 时间窗口内限制消耗token数
 */
@Slf4j
public class TokenRateLimitAdvisor implements StreamAdvisor, CallAdvisor {

	@Override
	public String getName() {
		return "token_limit";
	}

	@Override
	public int getOrder() {
		return DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 4;
	}

	@Override
	public Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain) {
	    if (isLimited()) {
            //TODO token limit error
            return null;
        }
	    
	    // TODO token usage process
	    return callAdvisorChain.nextCall(exchangeContext);
	}

	@Override
	public Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext, StreamAdvisorChain streamAdvisorChain) {
	    if (isLimited()) {
	        //TODO token limit error
	        return Flux.just(null);
	    }
	    Flux<DataBuffer> dataBufferStream = streamAdvisorChain.nextStream(exchangeContext);
		return dataBufferStream.map(dataBuffer -> {
		    log.debug("{} adviseStream invoked", getName());
		    // TODO token usage process
		    return dataBuffer;
		});
	}

	private boolean isLimited() {
		return false;
	}
}
