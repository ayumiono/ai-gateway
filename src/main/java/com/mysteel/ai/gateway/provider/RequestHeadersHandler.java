package com.mysteel.ai.gateway.provider;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.exceptions.RequestHeadersHandleException;

public interface RequestHeadersHandler {

	public void onRequestHeaders(ProxyExchangeContext cxt, String apiName) throws RequestHeadersHandleException;
	
}
