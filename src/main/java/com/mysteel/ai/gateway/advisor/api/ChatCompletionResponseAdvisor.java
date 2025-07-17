package com.mysteel.ai.gateway.advisor.api;

import java.io.IOException;
import java.util.function.Predicate;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.util.Assert;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.openai.model.ChatCompletion;
import com.mysteel.ai.gateway.provider.openai.model.ChatCompletionChunk;
import com.mysteel.ai.gateway.utils.JacksonUtils;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * @deprecated 还需要实现SSE协议的解码，仅处理DataBuffer是无效的
 */
public interface ChatCompletionResponseAdvisor extends StreamAdvisor, CallAdvisor {
    
    static Predicate<String> SSE_DONE_PREDICATE = "[DONE]"::equals;
	
	Scheduler DEFAULT_SCHEDULER = Schedulers.boundedElastic();
	
	@Override
	default Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain) {
		Assert.notNull(exchangeContext, "exchangeContext cannot be null");
		Assert.notNull(callAdvisorChain, "callAdvisorChain cannot be null");
		Assert.notNull(getScheduler(), "scheduler cannot be null");

		Mono<DataBuffer> chatClientResponse = callAdvisorChain.nextCall(exchangeContext);
		return chatClientResponse.map(response -> {
            byte[] bytes = new byte[response.readableByteCount()];
            response.read(bytes);
            response.readPosition(0);
            ChatCompletion entity = null;
            try {
                entity = JacksonUtils.OBJECT_MAPPER.readValue(bytes, ChatCompletion.class);
            } catch (IOException e) {
                //TODO
                e.printStackTrace();
            }
            after(entity);
            return response;
        });
	}
	
	@Override
	default Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext, StreamAdvisorChain streamAdvisorChain) {
		Assert.notNull(exchangeContext, "exchangeContext cannot be null");
		Assert.notNull(streamAdvisorChain, "streamAdvisorChain cannot be null");
		Assert.notNull(getScheduler(), "scheduler cannot be null");
		
		Flux<DataBuffer> chatClientResponseFlux = Mono.just(exchangeContext)
				.flatMapMany((req) -> streamAdvisorChain.nextStream(exchangeContext));

		return chatClientResponseFlux.map(response -> {
			byte[] bytes = new byte[response.readableByteCount()];
			response.read(bytes);
			
			//重置DataBuffer下标
			response.readPosition(0);
			
			if (SSE_DONE_PREDICATE.test(new String(bytes))) {
			    //last chunk flag
			} else {
			    ChatCompletionChunk chunk = null;
	            try {
	                chunk = JacksonUtils.OBJECT_MAPPER.readValue(bytes, ChatCompletionChunk.class);
	            } catch (IOException e) {
	                //TODO
	                e.printStackTrace();
	            }
	            after(chunk);
			}
			return response;
		}).onErrorResume(error -> Flux.error(new IllegalStateException("Stream processing failed", error)));
	}
	
	/**
	 * Logic to be executed after the rest of the advisor chain is called.
	 */
	void after(ChatCompletion event);
	
	void after(ChatCompletionChunk chunk);
	
	/**
	 * Scheduler used for processing the advisor logic when streaming.
	 */
	default Scheduler getScheduler() {
		return DEFAULT_SCHEDULER;
	}
	
}
