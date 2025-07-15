package com.mysteel.ai.gateway.provider;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;

public interface TransformResponseBodyHandler {

    public byte[] transformResponseBody(ProxyExchangeContext ctx, String apiName, byte[] responseBody) throws TransformationException;
    
}
