package com.mysteel.ai.gateway.extensions.rag;

import org.springframework.core.io.buffer.DataBuffer;

import com.mysteel.ai.gateway.advisor.api.BaseAdvisor;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;

public class RetrievalAugmentationAdvisor implements BaseAdvisor {

    @Override
    public String getName() {
        return "rag";
    }

    @Override
    public int getOrder() {
        return 0;
    }

    @Override
    public ProxyExchangeContext before(ProxyExchangeContext exchangeContext) {
        // TODO Auto-generated method stub
        return null;
    }

    @Override
    public DataBuffer after(DataBuffer originalResponse) {
        // TODO Auto-generated method stub
        return null;
    }

}
