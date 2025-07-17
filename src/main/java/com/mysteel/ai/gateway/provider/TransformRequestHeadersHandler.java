package com.mysteel.ai.gateway.provider;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;

public interface TransformRequestHeadersHandler {

    public void transformRequestHeaders(ProxyExchangeContext ctx, String apiName) throws TransformationException;
    
}
