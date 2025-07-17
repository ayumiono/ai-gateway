package com.mysteel.ai.gateway.extensions.statistics;

import com.mysteel.ai.gateway.advisor.api.ChatCompletionResponseAdvisor;
import com.mysteel.ai.gateway.provider.openai.model.ChatCompletion;
import com.mysteel.ai.gateway.provider.openai.model.ChatCompletionChunk;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class StatisticsAdvisor implements ChatCompletionResponseAdvisor {
    
	@Override
	public String getName() {
		return "statistics";
	}

	@Override
	public int getOrder() {
		return DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 3;
	}

	@Override
	public void after(ChatCompletion event) {
	    log.debug("{} after invoked", getName());
	}

    @Override
    public void after(ChatCompletionChunk chunk) {
        log.debug("{} after invoked", getName());
    }
}
