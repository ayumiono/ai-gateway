package com.mysteel.ai.gateway.provider;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.exceptions.RequestBodyHandleException;

public interface RequestBodyHandler {
    
	public void onRequestBody(ProxyExchangeContext cxt, byte[] requestBody, String apiName) throws RequestBodyHandleException;

}
