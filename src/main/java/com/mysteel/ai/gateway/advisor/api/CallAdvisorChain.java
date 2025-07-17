package com.mysteel.ai.gateway.advisor.api;

import java.util.List;

import org.springframework.core.io.buffer.DataBuffer;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;

import reactor.core.publisher.Mono;


public interface CallAdvisorChain {

	/**
	 * Invokes the next {@link CallAdvisor} in the {@link CallAdvisorChain} with the given
	 * request.
	 */
	Mono<DataBuffer> nextCall(ProxyExchangeContext exchangeContext);

	/**
	 * Returns the list of all the {@link CallAdvisor} instances included in this chain at
	 * the time of its creation.
	 */
	List<CallAdvisor> getCallAdvisors();
	
	void rechainAfter(CallAdvisor advisor);
	
}
