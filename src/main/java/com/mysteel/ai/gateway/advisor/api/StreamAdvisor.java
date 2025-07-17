package com.mysteel.ai.gateway.advisor.api;

import org.springframework.core.io.buffer.DataBuffer;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import reactor.core.publisher.Flux;

public interface StreamAdvisor extends Advisor {
    
	Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext, StreamAdvisorChain streamAdvisorChain);

}
