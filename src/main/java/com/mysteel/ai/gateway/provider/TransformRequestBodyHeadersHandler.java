package com.mysteel.ai.gateway.provider;

import org.springframework.http.HttpHeaders;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;

public interface TransformRequestBodyHeadersHandler {

    public byte[] transformRequestBodyHeaders(ProxyExchangeContext ctx, String apiName, byte[] body, HttpHeaders originalRequestHeaders) throws TransformationException;
    
}
