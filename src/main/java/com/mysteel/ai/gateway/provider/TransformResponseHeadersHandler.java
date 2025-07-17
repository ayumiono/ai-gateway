package com.mysteel.ai.gateway.provider;

import org.springframework.http.HttpHeaders;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;

public interface TransformResponseHeadersHandler {

    public void transformResponseHeaders(ProxyExchangeContext ctx, HttpHeaders originalResponseHeaders) throws TransformationException;
    
}
