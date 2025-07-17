package com.mysteel.ai.gateway.advisor.api;

import org.springframework.core.io.buffer.DataBuffer;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;

import reactor.core.publisher.Mono;

public interface CallAdvisor extends Advisor {
    
	Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain);

}
