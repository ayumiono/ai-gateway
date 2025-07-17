package com.mysteel.ai.gateway.provider;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;

public interface TransformRequestBodyHandler {

    public byte[] transformRequestBody(ProxyExchangeContext ctx, byte[] body) throws TransformationException;
    
}
