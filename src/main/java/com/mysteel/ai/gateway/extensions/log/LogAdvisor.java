package com.mysteel.ai.gateway.extensions.log;

import org.springframework.core.io.buffer.DataBuffer;

import lombok.extern.slf4j.Slf4j;
import com.mysteel.ai.gateway.advisor.api.BaseAdvisor;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;

/**
 * priority: DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 2
 */
@Slf4j
public class LogAdvisor implements BaseAdvisor {
	
	@Override
	public String getName() {
		return "log";
	}

	@Override
	public int getOrder() {
		return DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 2;
	}

	@Override
	public ProxyExchangeContext before(ProxyExchangeContext exchangeContext) {
		//TODO
		return exchangeContext;
	}

	@Override
	public DataBuffer after(DataBuffer originalResponse) {
		//TODO
		return originalResponse;
	}

}
