package com.mysteel.ai.gateway.advisor.api;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.util.Assert;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

public interface BaseAdvisor extends StreamAdvisor, CallAdvisor {
	
	Scheduler DEFAULT_SCHEDULER = Schedulers.boundedElastic();
	
	@Override
	default Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain) {
		Assert.notNull(exchangeContext, "request cannot be null");
		Assert.notNull(callAdvisorChain, "callAdvisorChain cannot be null");
		Mono<DataBuffer> mono = Mono.just(exchangeContext)
		        .publishOn(getScheduler())
		        .map(ctx -> before(ctx))
		        .flatMap(ctx -> callAdvisorChain.nextCall(ctx));
		return mono.map(response -> {
		    return after(response);
		});
	}

	@Override
	default Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext,
			StreamAdvisorChain streamAdvisorChain) {
		Assert.notNull(exchangeContext, "chatClientRequest cannot be null");
		Assert.notNull(streamAdvisorChain, "streamAdvisorChain cannot be null");
		Assert.notNull(getScheduler(), "scheduler cannot be null");
		
		Flux<DataBuffer> flux = Mono.just(exchangeContext)
			.publishOn(getScheduler())
			.map(request -> this.before(request))
			.flatMapMany(streamAdvisorChain::nextStream);

		return flux.map(response -> {
			return after(response);
		});
	}
	
	
	/**
	 * Logic to be executed before the rest of the advisor chain is called.
	 */
	ProxyExchangeContext before(ProxyExchangeContext exchangeContext);

	/**
	 * Logic to be executed after the rest of the advisor chain is called.
	 */
	DataBuffer after(DataBuffer originalResponse);
	
	/**
	 * 可用于切换advisor执行Scheduler
	 * Scheduler used for processing the advisor logic when streaming.
	 */
	default Scheduler getScheduler() {
		return DEFAULT_SCHEDULER;
	}
}
