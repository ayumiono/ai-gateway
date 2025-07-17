package com.mysteel.ai.gateway.advisor.api;

import java.util.List;

import org.springframework.core.io.buffer.DataBuffer;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;

import reactor.core.publisher.Flux;

public interface StreamAdvisorChain {
	
	/**
	 * Invokes the next {@link StreamAdvisor} in the {@link StreamAdvisorChain} with the
	 * given request.
	 */
	Flux<DataBuffer> nextStream(ProxyExchangeContext exchangeContext);

	/**
	 * Returns the list of all the {@link StreamAdvisor} instances included in this chain
	 * at the time of its creation.
	 */
	List<StreamAdvisor> getStreamAdvisors();
	
	void rechainAfter(StreamAdvisor advisor);

}
