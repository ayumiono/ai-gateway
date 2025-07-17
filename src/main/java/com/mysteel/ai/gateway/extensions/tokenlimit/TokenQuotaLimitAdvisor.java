package com.mysteel.ai.gateway.extensions.tokenlimit;

import org.springframework.core.io.buffer.DataBuffer;

import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.CallAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisor;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisorChain;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Token总配额
 */
public class TokenQuotaLimitAdvisor implements StreamAdvisor, CallAdvisor {

    @Override
    public String getName() {
        return "token_quota";
    }

    @Override
    public int getOrder() {
        return DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 4;
    }

    @Override
    public Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain) {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext, StreamAdvisorChain streamAdvisorChain) {
        // TODO Auto-generated method stub
        return null;
    }

}
